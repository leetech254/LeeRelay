package com.leetec.relay.receivers

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.SmsManager
import android.util.Log
import com.leetec.relay.database.LocalSmsStore
import com.leetec.relay.database.SendMarkerStore
import com.leetec.relay.dtos.SMSDTO
import com.leetec.relay.helpers.CallbackPart
import com.leetec.relay.helpers.DeliveryReport
import com.leetec.relay.helpers.DeviceLog
import com.leetec.relay.helpers.RateLimitGuard
import com.leetec.relay.helpers.SimReport
import com.leetec.relay.workers.RateLimitRetryWorker
import java.lang.reflect.Modifier

class SMSStatusReceiver : BroadcastReceiver() {
    companion object {
        private const val TAG = "SMSStatusReceiver"
        const val SMS_SENT = "SMS_SENT"
        const val SMS_DELIVERED = "SMS_DELIVERED"
        const val EXTRA_PUSH_RECEIVED_AT = "push_received_at"
        const val EXTRA_SEND_ATTEMPTED_AT = "send_attempted_at"
        const val EXTRA_SIM_REPORT = "sim_report"
        const val EXTRA_PART_INDEX = "part_index"
        const val EXTRA_PART_COUNT = "part_count"
        const val EXTRA_RECIPIENT = "recipient"
        const val EXTRA_MESSAGE = "message"
        const val EXTRA_SUBSCRIPTION_ID = "subscription_id"
        const val EXTRA_RATE_LIMIT_RETRY_ATTEMPT = "rate_limit_retry_attempt"
        private const val EXTRA_RADIO_ERROR_CODE = "errorCode"

        private fun getResultCodeName(resultCode: Int): String? {
            for (clazz in arrayOf<Class<*>>(SmsManager::class.java, Activity::class.java)) {
                try {
                    for (field in clazz.declaredFields) {
                        if (field.type != Int::class.javaPrimitiveType) continue
                        if (!Modifier.isStatic(field.modifiers) || !Modifier.isFinal(field.modifiers)) continue
                        if (!field.name.startsWith("RESULT_")) continue
                        field.isAccessible = true
                        if (field.getInt(null) == resultCode) return "${clazz.simpleName}.${field.name}"
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Reflection failed for ${clazz.simpleName}: ${e.message}")
                }
            }
            return null
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val smsId = intent.getStringExtra("sms_id")
        val smsBatchId = intent.getStringExtra("sms_batch_id")

        val smsDTO = SMSDTO().apply {
            this.smsId = smsId
            this.smsBatchId = smsBatchId
            // Carried through the pending intent from the send worker
            pushReceivedAtInMillis = intent.getLongExtra(EXTRA_PUSH_RECEIVED_AT, 0)
            sendAttemptedAtInMillis = intent.getLongExtra(EXTRA_SEND_ATTEMPTED_AT, 0)
            SimReport.fromJson(intent.getStringExtra(EXTRA_SIM_REPORT))?.let {
                simUsed = it.simUsed
                simSelection = it.selection
            }
            val part = CallbackPart.lookup(
                if (intent.hasExtra(EXTRA_PART_INDEX)) intent.getIntExtra(EXTRA_PART_INDEX, -1) else null,
                if (intent.hasExtra(EXTRA_PART_COUNT)) intent.getIntExtra(EXTRA_PART_COUNT, -1) else null,
                intent.dataString,
            )
            partIndex = part.index
            partCount = part.count
        }
        smsDTO.resultCode = resultCode

        when (intent.action) {
            SMS_SENT -> handleSentStatus(context, intent, resultCode, smsDTO)
            SMS_DELIVERED -> handleDeliveredStatus(context, intent, resultCode, smsDTO)
        }
    }

    private fun handleSentStatus(context: Context, intent: Intent, resultCode: Int, smsDTO: SMSDTO) {
        val timestamp = System.currentTimeMillis()
        if (intent.hasExtra(EXTRA_RADIO_ERROR_CODE)) {
            intent.getIntExtra(EXTRA_RADIO_ERROR_CODE, -1).takeIf { it >= 0 }?.let {
                smsDTO.radioErrorCode = it
            }
        }
        when (resultCode) {
            Activity.RESULT_OK -> {
                smsDTO.status = "SENT"
                smsDTO.sentAtInMillis = timestamp
                RateLimitGuard.recordSuccess(context)
                Log.d(TAG, "SMS sent successfully - ID: ${smsDTO.smsId}")
            }
            SmsManager.RESULT_ERROR_GENERIC_FAILURE -> {
                val radioCode = intent.getIntExtra(EXTRA_RADIO_ERROR_CODE, -1)
                var msg = "${part(smsDTO).label()} failed on the phone."
                if ((smsDTO.partCount ?: 1) > 1) {
                    msg += " One part of this long SMS was rejected; try a shorter message or split it into separate SMS messages."
                } else {
                    msg += " Common causes are no SMS credit, weak signal, or carrier blocking. Check the SIM balance and signal, then try again."
                }
                if (radioCode >= 0) msg += " Radio error code $radioCode."
                setFailed(smsDTO, timestamp, resultCode, msg)
                Log.e(TAG, "SMS failed to send - ID: ${smsDTO.smsId}, Error code: $resultCode, Error: $msg")
            }
            SmsManager.RESULT_ERROR_RADIO_OFF -> setFailed(smsDTO, timestamp, resultCode,
                "Mobile radio is off (e.g. airplane mode). Turn off airplane mode and ensure cellular is on.")
            SmsManager.RESULT_ERROR_NULL_PDU -> setFailed(smsDTO, timestamp, resultCode,
                "Message could not be sent; invalid format or carrier issue. Try a shorter message or different recipient.")
            SmsManager.RESULT_ERROR_NO_SERVICE -> setFailed(smsDTO, timestamp, resultCode,
                "No cellular service. Check signal and try again when you have coverage.")
            SmsManager.RESULT_ERROR_LIMIT_EXCEEDED -> {
                RateLimitGuard.recordRateLimit(context)
                setFailed(smsDTO, timestamp, resultCode,
                    "Device/carrier send limit reached. Automatic cooldown enabled; wait before sending more SMS or reduce Settings > Send Delay.")
                smsDTO.errorCode = "RATE_LIMIT"
            }
            SmsManager.RESULT_ERROR_SHORT_CODE_NOT_ALLOWED -> setFailed(smsDTO, timestamp, resultCode,
                "The phone asked whether LeeRelay may text this short code, and the request was denied. In Android settings, open Special app access > Premium SMS access and set LeeRelay to Always allow.")
            SmsManager.RESULT_ERROR_SHORT_CODE_NEVER_ALLOWED -> setFailed(smsDTO, timestamp, resultCode,
                "LeeRelay is blocked from texting short codes on this phone. In Android settings, open Special app access > Premium SMS access and set LeeRelay to Always allow.")
            SmsManager.RESULT_NETWORK_ERROR -> setFailed(smsDTO, timestamp, resultCode,
                "Network error while sending. Check signal and try again.")
            else -> {
                val msg = getResultCodeName(resultCode) ?: "Unknown error (code $resultCode)"
                setFailed(smsDTO, timestamp, resultCode, msg)
                Log.e(TAG, "SMS failed to send - ID: ${smsDTO.smsId}, Error: $msg")
            }
        }
        recordSendResult(context, intent, smsDTO)
        val retryAttempt = intent.getIntExtra(EXTRA_RATE_LIMIT_RETRY_ATTEMPT, 0)
        var retryScheduled = false
        if (resultCode == SmsManager.RESULT_ERROR_LIMIT_EXCEEDED &&
            smsDTO.partCount == 1 && retryAttempt == 0
        ) {
            val phone = intent.getStringExtra(EXTRA_RECIPIENT)
            val message = intent.getStringExtra(EXTRA_MESSAGE)
            val id = smsDTO.smsId
            if (!phone.isNullOrBlank() && !message.isNullOrBlank() && !id.isNullOrBlank()) {
                updateSMSStatus(context, smsDTO)
                LocalSmsStore.get(context).markQueuedForRateLimitRetry(id)
                RateLimitRetryWorker.schedule(
                    context, phone, message, id, smsDTO.smsBatchId.orEmpty(),
                    intent.getIntExtra(EXTRA_SUBSCRIPTION_ID, -1)
                )
                retryScheduled = true
                DeviceLog.log(context, "sms_rate_limit_retry_scheduled", "single-part retry after cooldown", id)
            }
        }
        DeviceLog.log(
            context, "sent_report",
            CallbackPart.sentDetail(part(smsDTO), resultCode, smsDTO.radioErrorCode),
            smsDTO.smsId,
        )
        if (!retryScheduled) updateSMSStatus(context, smsDTO)
    }

    // Moves the send marker on, so a later duplicate can restate this result
    private fun recordSendResult(context: Context, intent: Intent, smsDTO: SMSDTO) {
        val smsId = smsDTO.smsId ?: return
        val recipient = intent.getStringExtra(EXTRA_RECIPIENT) ?: return
        try {
            val sent = smsDTO.status == "SENT"
            SendMarkerStore.get(context).finish(
                smsId, recipient,
                if (sent) SendMarkerStore.SENT else SendMarkerStore.FAILED,
                if (sent) null else markerErrorCode(intent, smsDTO),
                if (sent) null else smsDTO.errorMessage,
            )
        } catch (e: Exception) {
            Log.w(TAG, "Could not update the send marker: ${e.message}")
        }
    }

    private fun markerErrorCode(intent: Intent, smsDTO: SMSDTO): String? {
        if (smsDTO.errorCode != "RATE_LIMIT") return smsDTO.errorCode
        val attempt = intent.getIntExtra(EXTRA_RATE_LIMIT_RETRY_ATTEMPT, 0).coerceAtLeast(0)
        return "RATE_LIMIT_RETRY_$attempt"
    }

    private fun handleDeliveredStatus(context: Context, intent: Intent, resultCode: Int, smsDTO: SMSDTO) {
        val timestamp = System.currentTimeMillis()
        val report = DeliveryReport.from(intent.getByteArrayExtra("pdu"), intent.getStringExtra("format"))
        smsDTO.deliveryReport = report
        when (resultCode) {
            // Every carrier status is reported as delivered. The server reads the raw status.
            Activity.RESULT_OK -> {
                smsDTO.status = "DELIVERED"
                smsDTO.deliveredAtInMillis = timestamp
                Log.d(TAG, "SMS delivery report - ID: ${smsDTO.smsId}, carrier status: ${report?.status}")
            }
            Activity.RESULT_CANCELED -> {
                val msg = "Delivery report was canceled (e.g. carrier does not support delivery receipts). Message may still have been delivered."
                smsDTO.status = "DELIVERY_FAILED"
                smsDTO.errorCode = resultCode.toString()
                smsDTO.errorMessage = msg
                Log.e(TAG, "SMS delivery failed - ID: ${smsDTO.smsId}, Error: $msg")
            }
            else -> {
                val msg = getResultCodeName(resultCode) ?: "Unknown delivery error (code $resultCode)"
                smsDTO.status = "DELIVERY_FAILED"
                smsDTO.errorCode = resultCode.toString()
                smsDTO.errorMessage = msg
                Log.e(TAG, "SMS delivery failed - ID: ${smsDTO.smsId}, Error: $msg")
            }
        }
        DeviceLog.log(
            context, "delivery_report",
            CallbackPart.deliveryDetail(
                part(smsDTO), resultCode == Activity.RESULT_OK, resultCode, report?.format, report?.status,
            ),
            smsDTO.smsId,
        )
        updateSMSStatus(context, smsDTO)
    }

    private fun part(smsDTO: SMSDTO) = CallbackPart(smsDTO.partIndex, smsDTO.partCount)

    private fun setFailed(smsDTO: SMSDTO, timestamp: Long, resultCode: Int, msg: String) {
        smsDTO.status = "FAILED"
        smsDTO.failedAtInMillis = timestamp
        smsDTO.errorCode = resultCode.toString()
        smsDTO.errorMessage = msg
    }

    private fun updateSMSStatus(context: Context, smsDTO: SMSDTO) {
        LocalSmsStore.get(context).updateStatus(
            smsDTO.smsId,
            smsDTO.status ?: "FAILED",
            sentAt = smsDTO.sentAtInMillis,
            deliveredAt = smsDTO.deliveredAtInMillis,
            failedAt = smsDTO.failedAtInMillis,
            errorCode = smsDTO.errorCode,
            errorMessage = smsDTO.errorMessage,
        )
    }
}
