package com.leetec.relay.services

import android.content.Context

// This build has no sticky notification service
object KeepAlive {
    const val AVAILABLE = false

    fun start(context: Context) {}

    fun stop(context: Context) {}
}
