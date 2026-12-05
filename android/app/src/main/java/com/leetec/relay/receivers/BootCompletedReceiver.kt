package com.leetec.relay.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.leetec.relay.ApiManager
import com.leetec.relay.AppConstants
import com.leetec.relay.BuildConfig
import com.leetec.relay.dtos.RegisterDeviceInputDTO
import com.leetec.relay.dtos.RegisterDeviceResponseDTO
import com.leetec.relay.helpers.InstallSource
import com.leetec.relay.helpers.ApiKeyStatus
import com.leetec.relay.helpers.Diagnostics
import com.leetec.relay.helpers.HeartbeatManager
import com.leetec.relay.helpers.PullClient
import com.leetec.relay.helpers.PushToken
import com.leetec.relay.helpers.SharedPreferenceHelper
import com.leetec.relay.services.KeepAlive
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class BootCompletedReceiver : BroadcastReceiver() {
    companion object {
        private const val TAG = "BootCompletedReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        Diagnostics.identify(context)

        // Checks the switch and the registration
        KeepAlive.start(context)

        val deviceId = SharedPreferenceHelper.getSharedPreferenceString(
            context, AppConstants.SHARED_PREFS_DEVICE_ID_KEY, ""
        ) ?: ""
        val apiKey = SharedPreferenceHelper.getSharedPreferenceString(
            context, AppConstants.SHARED_PREFS_API_KEY_KEY, ""
        ) ?: ""

        if (deviceId.isNotEmpty() && apiKey.isNotEmpty()) {
            updateDeviceInfo(context, deviceId, apiKey)

            val deviceEnabled = SharedPreferenceHelper.getSharedPreferenceBoolean(
                context, AppConstants.SHARED_PREFS_GATEWAY_ENABLED_KEY, false
            )
            if (deviceEnabled) {
                Log.i(TAG, "Device booted, scheduling heartbeat")
                HeartbeatManager.scheduleHeartbeat(context)
                PullClient.claimNow(context, "boot")
            }
        }
    }

    private fun updateDeviceInfo(context: Context, deviceId: String, apiKey: String) {
        PushToken.get(context).addOnCompleteListener { task ->
            val input = RegisterDeviceInputDTO().apply {
                fcmToken = task.result?.takeIf { task.isSuccessful }
                appVersionCode = BuildConfig.VERSION_CODE
                appVersionName = BuildConfig.VERSION_NAME
                installId = com.leetec.relay.helpers.InstallId.get(context)
                pullCapable = true
                InstallSource.applyTo(this, context)
            }

            Log.d(TAG, "Updating device info after boot - deviceId: $deviceId")

            ApiManager.getApiService()
                .updateDevice(deviceId, apiKey, input)
                .enqueue(object : Callback<RegisterDeviceResponseDTO> {
                    override fun onResponse(
                        call: Call<RegisterDeviceResponseDTO>,
                        response: Response<RegisterDeviceResponseDTO>
                    ) {
                        ApiKeyStatus.record(context, response.code(), apiKey)
                        if (response.isSuccessful) {
                            Log.d(TAG, "Device info updated successfully after boot")
                        } else {
                            Log.e(TAG, "Failed to update device info after boot. Response code: ${response.code()}")
                        }
                    }

                    override fun onFailure(call: Call<RegisterDeviceResponseDTO>, t: Throwable) {
                        Log.e(TAG, "Error updating device info after boot: ${t.message}")
                    }
                })
        }
    }
}
