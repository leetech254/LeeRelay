package com.leetec.relay.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.leetec.relay.database.LocalSmsStore
import com.leetec.relay.helpers.PreferredSim
import com.leetec.relay.helpers.RateLimitGuard
import com.leetec.relay.helpers.SMSHelper
import com.leetec.relay.helpers.SimLookup
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

/** Drains locally stored bulk recipients independently of the compose screen. */
class LocalBulkSendWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val batchId = inputData.getString(KEY_BATCH_ID) ?: return Result.failure()
        val context = applicationContext
        val store = LocalSmsStore.get(context)
        store.resetSendingBatch(batchId)
        val preferredSlot = inputData.getInt(KEY_SIM_SLOT, PreferredSim.NONE)
        val subscriptionId = if (preferredSlot != PreferredSim.NONE) {
            SimLookup.activeSubscriptionIdForSlot(context, preferredSlot)
        } else null
        if (preferredSlot != PreferredSim.NONE && subscriptionId == null) {
            store.failQueuedBatch(batchId, "Selected SIM is no longer available")
            return Result.failure()
        }

        val delayMs = inputData.getLong(KEY_DELAY_MS, 5_000L).coerceIn(1_000L, 3_600_000L)
        while (!isStopped) {
            val queued = store.queuedBatch(batchId, BATCH_CHUNK)
            if (queued.isEmpty()) return Result.success()
            for ((index, sms) in queued.withIndex()) {
                if (isStopped) return Result.retry()
                if (!store.markSending(sms.id)) continue
                RateLimitGuard.awaitIfNeeded(context)
                val sent = if (subscriptionId != null) {
                    SMSHelper.sendSMSFromSpecificSim(
                        sms.recipient, sms.body, subscriptionId, sms.id, "local-$batchId", context
                    )
                } else {
                    SMSHelper.sendSMS(sms.recipient, sms.body, sms.id, "local-$batchId", context)
                }
                if (!sent) {
                    // SMSHelper records the durable failure. Continue with other recipients.
                    continue
                }
                if (index < queued.lastIndex) delay(delayMs)
                if (elapsedRuntimeMs() >= MAX_RUNTIME_MS) return Result.retry()
            }
        }
        return Result.retry()
    }

    private fun elapsedRuntimeMs(): Long = System.currentTimeMillis() - runStartedAt

    companion object {
        private const val KEY_BATCH_ID = "batch_id"
        private const val KEY_SIM_SLOT = "sim_slot"
        private const val KEY_DELAY_MS = "delay_ms"
        private const val BATCH_CHUNK = 100
        private const val MAX_RUNTIME_MS = 8 * 60 * 1000L

        fun enqueue(context: Context, batchId: String, simSlot: Int, delayMs: Long) {
            val data = Data.Builder()
                .putString(KEY_BATCH_ID, batchId)
                .putInt(KEY_SIM_SLOT, simSlot)
                .putLong(KEY_DELAY_MS, delayMs)
                .build()
            val request = OneTimeWorkRequest.Builder(LocalBulkSendWorker::class.java)
                .setInputData(data)
                .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .addTag("leerelay-local-bulk-$batchId")
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "leerelay-local-bulk-$batchId", ExistingWorkPolicy.KEEP, request
            )
        }
    }

    private val runStartedAt = System.currentTimeMillis()
}
