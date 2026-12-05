package com.leetec.relay.ui.messages

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.leetec.relay.AppConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ComposeScreen(
    viewModel: ComposeViewModel = viewModel(),
    onNavigateBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val delaySeconds = remember {
        context.getSharedPreferences("PREF", 0).getInt(
            AppConstants.SHARED_PREFS_SMS_SEND_DELAY_SECONDS_KEY,
            AppConstants.DEFAULT_SMS_SEND_DELAY_SECONDS
        ).coerceIn(1, 3600)
    }
    var recipientInput by remember { mutableStateOf("") }
    var showBulkWarning by remember { mutableStateOf(false) }
    var dontShowBulkWarningAgain by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val preferences = remember { context.getSharedPreferences("PREF", 0) }
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val candidates = withContext(Dispatchers.IO) {
                    val text = context.contentResolver.openInputStream(uri)?.use { input ->
                        BufferedReader(InputStreamReader(input)).readText()
                    }.orEmpty()
                    parseBulkRecipientFile(text)
                }
                viewModel.addRecipients(candidates)
                Toast.makeText(context, "Imported ${candidates.size} recipient value(s)", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Could not read that CSV file", Toast.LENGTH_LONG).show()
            }
        }
    }

    LaunchedEffect(state.sendSuccess) {
        if (state.sendSuccess) {
            snackbarHostState.showSnackbar("SMS queued on this phone. Final status will appear in Activity.")
            viewModel.clearSuccess()
        }
    }

    LaunchedEffect(state.sendError) {
        state.sendError?.let { message ->
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
            viewModel.clearError()
        }
    }

    // The main frame already applies the navigation bar
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text("New Message", fontWeight = FontWeight.SemiBold)
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        // The window no longer shrinks for the keyboard on Android 15 and newer
        snackbarHost = { SnackbarHost(snackbarHostState, Modifier.imePadding()) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Recipients",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )

            if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Send SMS permission is not enabled", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onErrorContainer)
                        Text("Android will reject every send until SMS permission is allowed for LeeRelay.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                        TextButton(onClick = {
                            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                        }) { Text("Open SMS settings") }
                    }
                }
            }

            Text(
                text = "Add one number or paste a list separated by commas, semicolons, spaces, or new lines. Each recipient is saved and tracked separately.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Automatic pacing: ${delaySeconds}s between recipients. Change it in Settings > Send Delay.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = recipientInput,
                    onValueChange = { recipientInput = it },
                    modifier = Modifier.weight(1f),
                    label = { Text("Phone number(s)") },
                    placeholder = { Text("Paste one or many numbers") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    maxLines = 3
                )
                Button(
                    onClick = {
                        val numbers = recipientInput.split(',', ';', '\n', '\t')
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .distinct()
                        viewModel.addRecipients(numbers)
                        recipientInput = ""
                    },
                    enabled = recipientInput.split(',', ';', '\n', '\t').any { it.trim().isNotEmpty() }
                ) {
                    Text("Add all")
                }
            }
            OutlinedButton(
                onClick = { csvLauncher.launch(arrayOf("text/*", "text/csv", "application/csv")) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Import recipients from CSV")
            }

            if (state.recipients.isNotEmpty()) {
                Text(
                    text = "${state.recipients.size} recipient${if (state.recipients.size == 1) "" else "s"} selected",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    state.recipients.take(20).forEach { number ->
                        InputChip(
                            selected = false,
                            onClick = {},
                            label = { Text(number) },
                            border = InputChipDefaults.inputChipBorder(
                                enabled = true,
                                selected = false,
                                borderColor = MaterialTheme.colorScheme.outline,
                            ),
                            trailingIcon = {
                                IconButton(
                                    onClick = { viewModel.removeRecipient(number) },
                                    modifier = Modifier.size(18.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Remove",
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        )
                    }
                }
                if (state.recipients.size > 20) {
                    Text(
                        text = "Showing 20 of ${state.recipients.size}. All recipients remain saved and will be tracked individually.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (state.invalidRecipients.isNotEmpty()) {
                Text(
                    text = "Invalid recipient${if (state.invalidRecipients.size == 1) "" else "s"}: ${state.invalidRecipients.take(10).joinToString(", ")}${if (state.invalidRecipients.size > 10) " …and ${state.invalidRecipients.size - 10} more" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Divider()

            if (state.isSending) {
                val progress = if (state.sendTotal == 0) 0f else state.sendCompleted.toFloat() / state.sendTotal
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Text(
                    text = "Processing ${state.sendCompleted} of ${state.sendTotal} · ${state.sendFailed} failed · Activity updates automatically",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = "Message",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )

            OutlinedTextField(
                value = state.message,
                onValueChange = { viewModel.setMessage(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp),
                label = { Text("Type your message") },
                maxLines = 8,
                supportingText = {
                    Text("${state.message.length} characters · sent directly through this phone")
                }
            )

            Button(
                onClick = {
                    val warningDismissed = preferences.getBoolean(PREF_BULK_WARNING_DISMISSED, false)
                    if (state.recipients.size >= LARGE_BULK_WARNING_THRESHOLD && !warningDismissed) {
                        dontShowBulkWarningAgain = false
                        showBulkWarning = true
                    } else {
                        viewModel.sendSms()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isSending &&
                          state.recipients.isNotEmpty() &&
                          state.message.isNotEmpty()
            ) {
                if (state.isSending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sending...")
                } else {
                    Icon(
                        Icons.Default.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Send Message")
                }
            }
        }
    }

    if (showBulkWarning) {
        AlertDialog(
            onDismissRequest = { showBulkWarning = false },
            title = { Text("Large SMS batch") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "You are about to send ${state.recipients.size} SMS messages. LeeRelay will pace them, track each recipient separately, and automatically pause when the SIM or carrier rate limit is reached."
                    )
                    Text(
                        "Android may also show its own system confirmation for large SMS batches. LeeRelay cannot hide or override that required phone security prompt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = dontShowBulkWarningAgain,
                            onCheckedChange = { dontShowBulkWarningAgain = it }
                        )
                        Text("Don't show this LeeRelay warning again")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkWarning = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(onClick = {
                    if (dontShowBulkWarningAgain) {
                        preferences.edit().putBoolean(PREF_BULK_WARNING_DISMISSED, true).apply()
                    }
                    showBulkWarning = false
                    viewModel.sendSms()
                }) { Text("Continue") }
            }
        )
    }
}

private const val LARGE_BULK_WARNING_THRESHOLD = 50
private const val PREF_BULK_WARNING_DISMISSED = "LEERELAY_BULK_WARNING_DISMISSED"

/** Extracts phone-like cells from CSV, TSV, or plain-text lists without uploading the file. */
private fun parseBulkRecipientFile(text: String): List<String> = text
    .lineSequence()
    .flatMap { line ->
        line.split(',', ';', '\t').asSequence()
            .map { it.trim().trim('"', '\'') }
            .filter { value -> value.replace(Regex("[\\s().-]"), "").matches(Regex("\\+?[0-9*#]{3,20}")) }
    }
    .distinct()
    .toList()
