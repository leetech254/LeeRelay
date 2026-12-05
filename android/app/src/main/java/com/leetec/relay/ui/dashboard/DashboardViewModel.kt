package com.leetec.relay.ui.dashboard

import android.app.Application
import android.content.SharedPreferences
import androidx.lifecycle.AndroidViewModel
import com.leetec.relay.AppConstants
import com.leetec.relay.TextbeeUtils
import com.leetec.relay.database.LocalSmsStore
import com.leetec.relay.dtos.SimInfoDTO
import com.leetec.relay.dtos.SubscriptionResponse
import com.leetec.relay.dtos.UserProfile
import com.leetec.relay.helpers.AppNotice
import com.leetec.relay.helpers.NoticeNotifier
import com.leetec.relay.helpers.Notices
import com.leetec.relay.helpers.SharedPreferenceHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Dashboard state for the phone-only build. Network profile and subscription are intentionally unused. */
data class DashboardState(
    val deviceName: String = "",
    val deviceId: String = "",
    val isGatewayEnabled: Boolean = false,
    val lastHeartbeatMs: Long? = null,
    val isTogglingGateway: Boolean = false,
    val subscription: SubscriptionResponse? = null,
    val isSubscriptionLoading: Boolean = false,
    val subscriptionUnavailable: Boolean = false,
    val userProfile: UserProfile? = null,
    val availableSims: List<SimInfoDTO> = emptyList(),
    val isReceiveSmsEnabled: Boolean = false,
    val notices: List<AppNotice> = emptyList(),
    val isApiKeyRejected: Boolean = false,
    val userMessage: String? = null,
    val sentCount: Int = 0,
    val receivedCount: Int = 0,
)

class DashboardViewModel(app: Application) : AndroidViewModel(app) {
    private val context get() = getApplication<Application>().applicationContext
    private val _state = MutableStateFlow(DashboardState())
    val state: StateFlow<DashboardState> = _state.asStateFlow()

    private val bannerListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            AppConstants.SHARED_PREFS_CONFIG_NOTICE_KEY,
            AppConstants.SHARED_PREFS_CONFIG_NOTICES_SAVED_AT_KEY,
            AppConstants.SHARED_PREFS_NOTICE_CLOSED_IDS_KEY,
            AppConstants.SHARED_PREFS_RECEIVE_SMS_ENABLED_KEY -> loadLocalState()
        }
    }

    init {
        loadLocalState()
        SharedPreferenceHelper.preferences(context).registerOnSharedPreferenceChangeListener(bannerListener)
    }

    override fun onCleared() {
        SharedPreferenceHelper.preferences(context).unregisterOnSharedPreferenceChangeListener(bannerListener)
    }

    fun loadBanners() {
        _state.update { it.copy(notices = Notices.visible(context), isApiKeyRejected = false) }
        NoticeNotifier.cancelHidden(context)
    }

    fun closeNotice(id: String) {
        Notices.close(context, id)
        loadBanners()
    }

    fun refresh() = loadLocalState()

    private fun loadLocalState() {
        val name = SharedPreferenceHelper.getSharedPreferenceString(context, AppConstants.SHARED_PREFS_DEVICE_NAME_KEY, "")
            ?.ifBlank { "This phone" } ?: "This phone"
        val id = SharedPreferenceHelper.getSharedPreferenceString(context, AppConstants.SHARED_PREFS_DEVICE_ID_KEY, "") ?: ""
        val sims = try { TextbeeUtils.collectSimInfo(context) } catch (_: Exception) { emptyList() }
        val enabled = SharedPreferenceHelper.getSharedPreferenceBoolean(context, AppConstants.SHARED_PREFS_GATEWAY_ENABLED_KEY, true)
        val receive = SharedPreferenceHelper.getSharedPreferenceBoolean(context, AppConstants.SHARED_PREFS_RECEIVE_SMS_ENABLED_KEY, true)
        val store = LocalSmsStore.get(context)
        _state.update {
            it.copy(
                deviceName = name,
                deviceId = id,
                isGatewayEnabled = enabled,
                availableSims = sims,
                isReceiveSmsEnabled = receive,
                isSubscriptionLoading = false,
                subscriptionUnavailable = false,
                sentCount = store.count("sent"),
                receivedCount = store.count("received"),
            )
        }
        loadBanners()
    }

    fun consumeUserMessage() = _state.update { it.copy(userMessage = null) }

    fun setReceiveSms(enabled: Boolean) {
        SharedPreferenceHelper.setSharedPreferenceBoolean(context, AppConstants.SHARED_PREFS_RECEIVE_SMS_ENABLED_KEY, enabled)
        _state.update { it.copy(isReceiveSmsEnabled = enabled, userMessage = if (enabled) "Incoming SMS storage enabled" else "Incoming SMS storage disabled") }
    }

    fun toggleGateway(enabled: Boolean) {
        SharedPreferenceHelper.setSharedPreferenceBoolean(context, AppConstants.SHARED_PREFS_GATEWAY_ENABLED_KEY, enabled)
        _state.update { it.copy(isGatewayEnabled = enabled, userMessage = if (enabled) "Phone gateway enabled" else "Phone gateway disabled") }
    }
}
