package com.leetec.relay.workers

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.leetec.relay.database.SendMarkerStore
import com.leetec.relay.helpers.RateLimitGuard
import com.leetec.relay.helpers.SMSHelper
import java.util.concurrent.TimeUnit

/** Retries only one single-part SMS after an explicit carrier/device rate limit. */
class RateLimitRetryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val phone = inputData.getString(KEY_PHONE) ?: return Result.failure()
        val message = inputData.getString(KEY_MESSAGE) ?: return Result.failure()
        val smsId = inputData.getString(KEY_SMS_ID) ?: return Result.failure()
        val batchId = inputData.getString(KEY_BATCH_ID).orEmpty()
        val subscriptionId = inputData.getInt(KEY_SUBSCRIPTION_ID, -1)
        val markers = SendMarkerStore.get(applicationContext)
        if (!markers.beginRateLimitRetry(smsId, phone)) return Result.success()

        val sent = if (subscriptionId >= 0) {
            SMSHelper.sendSMSFromSpecificSim(
                phone, message, subscriptionId, smsId, batchId, applicationContext,
                retryAttempt = 1
            )
        } else {
            SMSHelper.sendSMS(
                phone, message, smsId, batchId, applicationContext,
                retryAttempt = 1
            )
        }
        return if (sent) Result.success() else Result.failure()
    }

    companion object {
        private const val KEY_PHONE = "phone"
        private const val KEY_MESSAGE = "message"
        private const val KEY_SMS_ID = "sms_id"
        private const val KEY_BATCH_ID = "batch_id"
        private const val KEY_SUBSCRIPTION_ID = "subscription_id"

        fun schedule(
            context: Context,
            phone: String,
            message: String,
            smsId: String,
            batchId: String,
            subscriptionId: Int
        ) {
            val data = Data.Builder()
                .putString(KEY_PHONE, phone)
                .putString(KEY_MESSAGE, message)
                .putString(KEY_SMS_ID, smsId)
                .putString(KEY_BATCH_ID, batchId)
                .putInt(KEY_SUBSCRIPTION_ID, subscriptionId)
                .build()
            val delay = RateLimitGuard.cooldownRemainingMs(context).coerceAtLeast(1_000L)
            val request = OneTimeWorkRequest.Builder(RateLimitRetryWorker::class.java)
                .setInputData(data)
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setConstraints(Constraints.Builder().build())
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .addTag("leerelay-rate-limit-retry")
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "leerelay-rate-limit-retry-$smsId",
                ExistingWorkPolicy.KEEP,
                request
            )
        }
    }
}
