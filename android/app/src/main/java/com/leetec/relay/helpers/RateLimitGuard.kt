package com.leetec.relay.helpers

import android.content.Context
import kotlinx.coroutines.delay

/** Local carrier-safe pacing shared by bulk sends and callback-driven rate-limit reports. */
object RateLimitGuard {
    private const val PREFS = "PREF"
    private const val UNTIL = "SMS_RATE_LIMIT_COOLDOWN_UNTIL"
    private const val LEVEL = "SMS_RATE_LIMIT_BACKOFF_LEVEL"
    private const val MAX_LEVEL = 5

    suspend fun awaitIfNeeded(context: Context) {
        val remaining = cooldownRemainingMs(context)
        if (remaining > 0) delay(remaining)
    }

    fun cooldownRemainingMs(context: Context): Long =
        (context.getSharedPreferences(PREFS, 0).getLong(UNTIL, 0L) - System.currentTimeMillis()).coerceAtLeast(0L)

    fun recordRateLimit(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, 0)
        val level = (prefs.getInt(LEVEL, 0) + 1).coerceAtMost(MAX_LEVEL)
        val seconds = (30L shl (level - 1)).coerceAtMost(900L)
        prefs.edit()
            .putInt(LEVEL, level)
            .putLong(UNTIL, System.currentTimeMillis() + seconds * 1000L)
            .apply()
        DeviceLog.log(context, "sms_rate_limit_backoff", "${seconds}s cooldown, level $level", null)
    }

    fun recordSuccess(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, 0)
        if (prefs.getInt(LEVEL, 0) != 0) prefs.edit().putInt(LEVEL, 0).remove(UNTIL).apply()
    }
}
