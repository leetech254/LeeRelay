package com.leetec.relay.ui.messages

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.leetec.relay.AppConstants
import com.leetec.relay.database.LocalSmsStore
import com.leetec.relay.helpers.PreferredSim
import com.leetec.relay.workers.LocalBulkSendWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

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
    fun clearSuccess() {
        _state.update {
            it.copy(
                sendSuccess = false,
                isSending = false,
                recipients = emptyList(),
                invalidRecipients = emptyList(),
                message = ""
            )
        }
    }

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
        _state.update { it.copy(isSending = true) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val batchId = UUID.randomUUID().toString()
                val preferredSlot = PreferredSim.slot(context)
                val delaySeconds = context.getSharedPreferences("PREF", 0)
                    .getInt(AppConstants.SHARED_PREFS_SMS_SEND_DELAY_SECONDS_KEY, AppConstants.DEFAULT_SMS_SEND_DELAY_SECONDS)
                    .coerceIn(1, 3600)
                val inserted = LocalSmsStore.get(context).insertOutgoingBatch(
                    current.recipients, current.message, batchId
                )
                LocalBulkSendWorker.enqueue(context, batchId, preferredSlot, delaySeconds * 1000L)
                withContext(Dispatchers.Main.immediate) {
                    _state.update {
                        it.copy(
                            isSending = true,
                            sendTotal = inserted,
                            sendCompleted = 0,
                            sendFailed = 0,
                            sendSuccess = inserted > 0,
                            sendError = null
                        )
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main.immediate) {
                    _state.update {
                        it.copy(isSending = false, sendSuccess = false, sendError = "Could not start the local bulk queue: ${e.message ?: "unknown error"}")
                    }
                }
            }
        }
    }

    private fun showError(message: String) {
        _state.update { it.copy(sendError = message, sendSuccess = false) }
    }
}
