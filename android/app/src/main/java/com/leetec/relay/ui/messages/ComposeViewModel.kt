package com.leetec.relay.ui.messages

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.leetec.relay.AppConstants
import com.leetec.relay.database.LocalSmsStore
import com.leetec.relay.helpers.PreferredSim
import com.leetec.relay.helpers.RateLimitGuard
import com.leetec.relay.helpers.SMSHelper
import com.leetec.relay.helpers.SimLookup
import com.leetec.relay.helpers.SimReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun normalizeRecipient(value: String): String = value.trim()
    .replace(Regex("[\\s().-]"), "")

private fun validRecipient(value: String): Boolean =
    value.matches(Regex("\\+?[0-9*#]{3,20}"))

data class ComposeState(
    val recipients: List<String> = emptyList(),
    val invalidRecipients: List<String> = emptyList(),
    val message: String = "",
    val isSending: Boolean = false,
    val sendTotal: Int = 0,
    val sendCompleted: Int = 0,
    val sendFailed: Int = 0,
    val sendError: String? = null,
    val upgradeUrl: String? = null,
    val sendSuccess: Boolean = false
)

class ComposeViewModel(app: Application) : AndroidViewModel(app) {
    private val context = getApplication<Application>().applicationContext
    private val _state = MutableStateFlow(ComposeState())
    val state: StateFlow<ComposeState> = _state.asStateFlow()

    fun addRecipient(number: String) = addRecipients(listOf(number))

    fun addRecipients(numbers: List<String>) {
        if (numbers.isEmpty()) return
        _state.update { state ->
            val recipients = LinkedHashSet(state.recipients)
            val invalid = LinkedHashSet(state.invalidRecipients)
            numbers.asSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach { raw ->
                    val normalized = normalizeRecipient(raw)
                    if (validRecipient(normalized)) {
                        recipients.add(normalized)
                        invalid.remove(raw)
                    } else {
                        invalid.add(raw)
                    }
                }
            state.copy(
                recipients = recipients.toList(),
                invalidRecipients = invalid.toList(),
                sendError = null,
                sendSuccess = false
            )
        }
    }

    fun removeRecipient(number: String) {
        _state.update { it.copy(recipients = it.recipients - number) }
    }

    fun setMessage(msg: String) {
        _state.update { it.copy(message = msg, sendError = null, sendSuccess = false) }
    }

    fun clearError() { _state.update { it.copy(sendError = null, upgradeUrl = null) } }
    fun clearSuccess() { _state.update { it.copy(sendSuccess = false, message = "") } }

    fun sendSms() {
        val current = _state.value
        val invalid = current.recipients.filterNot(::validRecipient)
        when {
            current.recipients.isEmpty() -> return showError("Add at least one valid recipient.")
            current.invalidRecipients.isNotEmpty() -> return showError("Remove invalid recipient(s) before sending.")
            invalid.isNotEmpty() -> return showError("Invalid phone number: ${invalid.first()}")
            current.message.isBlank() -> return showError("Enter a message before sending.")
            current.message.length > 10000 -> return showError("Message is too long for local SMS sending.")
            current.isSending -> return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _state.update {
                it.copy(
                    isSending = true,
                    sendTotal = current.recipients.size,
                    sendCompleted = 0,
                    sendFailed = 0,
                    sendError = null,
                    sendSuccess = false
                )
            }
            val store = LocalSmsStore.get(context)
            val preferredSlot = PreferredSim.slot(context)
            val preferredSubscriptionId = if (preferredSlot != PreferredSim.NONE) {
                SimLookup.activeSubscriptionIdForSlot(context, preferredSlot)
            } else null
            val delaySeconds = context.getSharedPreferences("PREF", 0)
                .getInt(AppConstants.SHARED_PREFS_SMS_SEND_DELAY_SECONDS_KEY, AppConstants.DEFAULT_SMS_SEND_DELAY_SECONDS)
                .coerceIn(1, 3600)
            val delayMs = delaySeconds * 1000L
            var queued = 0
            var failed = 0
            val failureReasons = mutableListOf<String>()
            current.recipients.forEachIndexed { index, recipient ->
                RateLimitGuard.awaitIfNeeded(context)
                val smsId = store.insertOutgoing(recipient, current.message)
                try {
                    if (preferredSlot != PreferredSim.NONE && preferredSubscriptionId == null) {
                        failed++
                        store.updateStatus(
                            smsId, "FAILED", failedAt = System.currentTimeMillis(),
                            errorCode = SimReport.ERROR_SIM_SLOT_EMPTY,
                            errorMessage = "Selected SIM ${preferredSlot + 1} is not active. Choose Default SIM or another active SIM in Settings."
                        )
                        failureReasons += store.errorMessage(smsId).orEmpty()
                    } else if (preferredSubscriptionId != null && SMSHelper.sendSMSFromSpecificSim(
                            recipient, current.message, preferredSubscriptionId, smsId, "local-$smsId", context
                        )) {
                        queued++
                    } else if (preferredSlot == PreferredSim.NONE && SMSHelper.sendSMS(
                            recipient, current.message, smsId, "local-$smsId", context
                        )) {
                        queued++
                    } else {
                        failed++
                        failureReasons += store.errorMessage(smsId) ?: "Android could not queue this SMS"
                    }
                } catch (e: Exception) {
                    failed++
                    failureReasons += e.message ?: "Local SMS error"
                    store.updateStatus(smsId, "FAILED", failedAt = System.currentTimeMillis(), errorCode = "LOCAL_SEND_ERROR", errorMessage = e.message ?: "Local SMS error")
                }
                withContext(Dispatchers.Main.immediate) {
                    _state.update { it.copy(sendCompleted = index + 1, sendFailed = failed) }
                }
                if (index < current.recipients.lastIndex) delay(delayMs)
            }
            withContext(Dispatchers.Main.immediate) {
                _state.update {
                    it.copy(
                        isSending = false,
                        sendSuccess = queued > 0 && failed == 0,
                        sendError = when {
                            failed == 0 -> null
                            queued == 0 -> "No messages were queued. ${failureReasons.distinct().take(2).joinToString("; ")}"
                            else -> "$queued queued, $failed failed. See Activity for individual status."
                        }
                    )
                }
            }
        }
    }

    private fun showError(message: String) {
        _state.update { it.copy(sendError = message, sendSuccess = false) }
    }
}
