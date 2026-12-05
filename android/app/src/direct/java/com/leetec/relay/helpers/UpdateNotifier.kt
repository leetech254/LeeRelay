package com.leetec.relay.helpers

import android.content.Context

// Standalone builds do not open external download pages.
object UpdateNotifier {
    fun shouldNotify(enabled: Boolean, latestCode: Int, installedCode: Int, lastNotifiedCode: Int): Boolean =
        enabled && latestCode > installedCode && latestCode != lastNotifiedCode

    fun downloadUrl(): String? = null

    fun maybeNotify(context: Context) = Unit
}
