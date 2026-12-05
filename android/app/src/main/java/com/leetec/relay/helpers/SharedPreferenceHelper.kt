package com.leetec.relay.helpers

import android.content.Context
import android.content.SharedPreferences

object SharedPreferenceHelper {
    private const val PREF_FILE = "PREF"
    private val secureKeys = setOf(
        "API_KEY",
        "DEVICE_ID",
        "ACCOUNT_EMAIL",
    )

    private fun isSecure(key: String) = key in secureKeys

    // For a screen that observes changes
    @JvmStatic
    fun preferences(context: Context): SharedPreferences = context.getSharedPreferences(PREF_FILE, 0)

    @JvmStatic
    fun setSharedPreferenceString(context: Context, key: String, value: String) {
        if (isSecure(key)) {
            if (SecureLocalStore.put(context, key, value)) {
                context.getSharedPreferences(PREF_FILE, 0).edit().remove(key).apply()
            }
        } else {
            context.getSharedPreferences(PREF_FILE, 0).edit().putString(key, value).apply()
        }
    }

    @JvmStatic
    fun setSharedPreferenceInt(context: Context, key: String, value: Int) {
        context.getSharedPreferences(PREF_FILE, 0).edit().putInt(key, value).apply()
    }

    // Written before it returns, for a caller that may be stopped right after
    @JvmStatic
    fun commitSharedPreferenceInt(context: Context, key: String, value: Int): Boolean =
        context.getSharedPreferences(PREF_FILE, 0).edit().putInt(key, value).commit()

    @JvmStatic
    fun setSharedPreferenceLong(context: Context, key: String, value: Long) {
        context.getSharedPreferences(PREF_FILE, 0).edit().putLong(key, value).apply()
    }

    @JvmStatic
    fun setSharedPreferenceBoolean(context: Context, key: String, value: Boolean) {
        context.getSharedPreferences(PREF_FILE, 0).edit().putBoolean(key, value).apply()
    }

    @JvmStatic
    fun getSharedPreferenceString(context: Context, key: String, defValue: String?): String? {
        if (!isSecure(key)) return context.getSharedPreferences(PREF_FILE, 0).getString(key, defValue)
        SecureLocalStore.get(context, key)?.let { return it }
        // One-time migration from versions that stored these values in plain XML.
        val legacy = context.getSharedPreferences(PREF_FILE, 0).getString(key, null)
        if (legacy != null && SecureLocalStore.put(context, key, legacy)) {
            context.getSharedPreferences(PREF_FILE, 0).edit().remove(key).apply()
        }
        return legacy ?: defValue
    }

    @JvmStatic
    fun getSharedPreferenceInt(context: Context, key: String, defValue: Int): Int {
        return context.getSharedPreferences(PREF_FILE, 0).getInt(key, defValue)
    }

    @JvmStatic
    fun getSharedPreferenceLong(context: Context, key: String, defValue: Long): Long {
        return context.getSharedPreferences(PREF_FILE, 0).getLong(key, defValue)
    }

    @JvmStatic
    fun getSharedPreferenceBoolean(context: Context, key: String, defValue: Boolean): Boolean {
        return context.getSharedPreferences(PREF_FILE, 0).getBoolean(key, defValue)
    }

    @JvmStatic
    fun clearSharedPreference(context: Context, key: String) {
        if (isSecure(key)) {
            SecureLocalStore.remove(context, key)
            context.getSharedPreferences(PREF_FILE, 0).edit().remove(key).apply()
        } else {
            context.getSharedPreferences(PREF_FILE, 0).edit().remove(key).apply()
        }
    }
}
