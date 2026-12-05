package com.leetec.relay.helpers

import android.content.Context
import android.widget.Toast

// External website navigation is intentionally disabled in the standalone app.
object Links {
    fun open(context: Context, url: String): Boolean {
        Toast.makeText(context, "This action is available inside LeeRelay.", Toast.LENGTH_SHORT).show()
        return false
    }
}
