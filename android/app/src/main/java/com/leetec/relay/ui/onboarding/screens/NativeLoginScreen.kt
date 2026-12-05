package com.leetec.relay.ui.onboarding.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.leetec.relay.AppConstants
import com.leetec.relay.helpers.SharedPreferenceHelper
import java.security.MessageDigest
import java.util.UUID

private const val LOCAL_PASSWORD_HASH = "LOCAL_ACCOUNT_PASSWORD_HASH"

private fun digest(value: String): String = MessageDigest.getInstance("SHA-256")
    .digest(value.toByteArray()).joinToString("") { "%02x".format(it) }

private fun localKey(email: String): String = "local_${digest(email.lowercase()).take(24)}_${UUID.randomUUID()}"

@Composable
fun NativeLoginScreen(
    onBack: () -> Unit,
    onSuccess: (String) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var email by rememberSaveable { mutableStateOf(SharedPreferenceHelper.getSharedPreferenceString(context, AppConstants.SHARED_PREFS_ACCOUNT_EMAIL_KEY, "") ?: "") }
    var password by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val existing = remember { context.getSharedPreferences("PREF", Context.MODE_PRIVATE).getString(LOCAL_PASSWORD_HASH, null) }
    val isCreate = existing.isNullOrBlank()
    BackHandler(enabled = !loading, onBack = onBack)

    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp)) {
        Text(if (isCreate) "Create a local LeeRelay account" else "Unlock LeeRelay", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text("Your account, local API-equivalent key, device identity, and SMS history stay on this phone. No website or network login is used.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(email, { email = it; error = null }, label = { Text("Account name or email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(password, { password = it; error = null }, label = { Text(if (isCreate) "Create password" else "Password") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 12.dp)) }
        Spacer(Modifier.height(24.dp))
        Button(enabled = email.isNotBlank() && password.length >= 6 && !loading, onClick = {
            loading = true
            val normalized = email.trim().lowercase()
            val hash = digest(normalized + ":" + password)
            val prefs = context.getSharedPreferences("PREF", Context.MODE_PRIVATE)
            if (!isCreate && hash != existing) {
                error = "Incorrect local password."
                loading = false
            } else {
                prefs.edit().putString(LOCAL_PASSWORD_HASH, hash).apply()
                SharedPreferenceHelper.setSharedPreferenceString(context, AppConstants.SHARED_PREFS_ACCOUNT_EMAIL_KEY, email.trim())
                onSuccess(localKey(normalized))
                loading = false
            }
        }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            if (loading) CircularProgressIndicator(modifier = Modifier.size(20.dp)) else Text(if (isCreate) "Create account" else "Unlock phone")
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onBack, enabled = !loading, modifier = Modifier.fillMaxWidth()) { Text("Back") }
    }
}
