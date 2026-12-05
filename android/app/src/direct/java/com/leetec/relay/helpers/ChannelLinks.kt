package com.leetec.relay.helpers

// External links are intentionally disabled in the standalone app build.
// Connection, credentials, device linking, and gateway controls stay in-app.
object ChannelLinks {
    val home: String? = null
    val register: String? = null
    val dashboard: String? = null
    val account: String? = null
    val pricing: String? = null
    val quotaUpgrade: String? = null
    val docs: String? = null
    val community: String? = null
    val communityTitle: String? = null
    val smsPermissionGuide: String? = null
    val SUPPORT: String? = null

    // Fixed texts for limit errors. Null shows the server message.
    val sendLimitText: String? = null
    val deviceLimitText: String? = null

    // Intro of the restricted settings steps. Null keeps the shared text.
    val restrictedSettingsIntro: String? = null
}
