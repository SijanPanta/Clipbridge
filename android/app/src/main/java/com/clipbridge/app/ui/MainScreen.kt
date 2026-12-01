package com.clipbridge.app.ui

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.clipbridge.app.data.ClipboardReadResult
import com.clipbridge.app.data.readClipboard
import com.clipbridge.app.data.writeClipboard

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val state = viewModel.ui.value
    val context = LocalContext.current

    Scaffold { padding ->
        Column(
            modifier =
                Modifier
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
                    .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "ClipBridge",
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = "Share plain-text clipboard items with a PC on the same Wi-Fi.",
                style = MaterialTheme.typography.bodyMedium,
            )

            SectionCard(title = "Connected PC") {
                val paired = state.paired
                if (paired == null) {
                    Text("No PC connected. Find one below or enter its address manually.")
                } else {
                    Text(paired.name, style = MaterialTheme.typography.titleMedium)
                    Text("${paired.host}:${paired.port}")
                    Text(
                        text = paired.fingerprint,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(
                        modifier = Modifier.padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                val manager =
                                    context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                when (val result = readClipboard(context, manager)) {
                                    is ClipboardReadResult.Text -> viewModel.sendClipboard(result.value)
                                    ClipboardReadResult.NonText ->
                                        viewModel.reportStatus("Clipboard has no text to send")
                                    ClipboardReadResult.Unavailable ->
                                        viewModel.reportStatus("Clipboard is empty or unavailable")
                                }
                            },
                            enabled = !state.isWorking,
                        ) {
                            Text("Send clipboard")
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.receiveClipboard { text ->
                                    val manager =
                                        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    writeClipboard(manager, text)
                                }
                            },
                            enabled = !state.isWorking,
                        ) {
                            Text("Get clipboard")
                        }
                    }
                    OutlinedButton(
                        onClick = viewModel::forget,
                        modifier = Modifier.padding(top = 8.dp),
                    ) {
                        Text("Disconnect")
                    }
                }
            }

            SectionCard(title = "Quick Settings tiles") {
                Text("Add \"PC send\" and \"PC get\" from the Quick Settings edit screen.")
                Text("Send reads the current text. Get places the PC clipboard on the phone.")
            }

            SectionCard(title = "Discovered PCs") {
                if (state.discovered.isEmpty()) {
                    Text("No PCs found. Start the PC app and make sure both devices use the same Wi-Fi.")
                }
                state.discovered.forEach { device ->
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        Text(device.name, style = MaterialTheme.typography.titleSmall)
                        Text("${device.host}:${device.port}")
                        Text(
                            text = device.fingerprint,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Button(
                            onClick = { viewModel.connectDiscovered(device) },
                            enabled = !state.isWorking,
                            modifier = Modifier.padding(top = 6.dp),
                        ) {
                            Text("Connect")
                        }
                    }
                }
            }

            SectionCard(title = "Manual connection") {
                OutlinedTextField(
                    value = state.manualHost,
                    onValueChange = viewModel::onManualHostChange,
                    label = { Text("PC IP address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.manualPort,
                    onValueChange = viewModel::onManualPortChange,
                    label = { Text("Port") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = viewModel::connectManual,
                    enabled = !state.isWorking,
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Text("Connect")
                }
            }

            if (state.status.isNotBlank()) {
                Card(colors = CardDefaults.cardColors()) {
                    Text(
                        text = state.status,
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Column(modifier = Modifier.padding(top = 8.dp)) {
                content()
            }
        }
    }
}
