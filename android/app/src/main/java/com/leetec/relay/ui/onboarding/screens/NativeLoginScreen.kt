package com.leetec.relay.ui.onboarding.screens

import android.os.Build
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
import com.leetec.relay.ApiManagerKt
import com.leetec.relay.dtos.NativeLoginInput
import kotlinx.coroutines.launch

@Composable
fun NativeLoginScreen(
    onBack: () -> Unit,
    onSuccess: (String) -> Unit,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    BackHandler(enabled = !loading, onBack = onBack)

    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp)) {
        Text("Connect your LeeRelay account", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text("Use the same account as the LeeRelay website. Your API credential is stored securely on this phone and the device will appear in the web dashboard.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(email, { email = it; error = null }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(password, { password = it; error = null }, label = { Text("Password") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 12.dp)) }
        Spacer(Modifier.height(24.dp))
        Button(enabled = email.isNotBlank() && password.length >= 8 && !loading, onClick = {
            loading = true
            scope.launch {
                try {
                    val response = ApiManagerKt.getApiService().nativeLogin(
                        NativeLoginInput(email.trim(), password, "${Build.BRAND} ${Build.MODEL}".trim())
                    )
                    val key = response.body()?.data?.apiKey
                    if (response.isSuccessful && !key.isNullOrBlank()) onSuccess(key)
                    else error = when (response.code()) {
                        401 -> "Invalid LeeRelay email or password."
                        404 -> "LeeRelay remote login is not available on this server."
                        else -> "Could not connect account (${response.code()}). Try again."
                    }
                } catch (_: Exception) {
                    error = "Could not reach relay.leetec.xyz. Check your internet connection."
                } finally { loading = false }
            }
        }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            if (loading) CircularProgressIndicator(modifier = Modifier.size(20.dp)) else Text("Connect account")
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onBack, enabled = !loading, modifier = Modifier.fillMaxWidth()) { Text("Back") }
    }
}
