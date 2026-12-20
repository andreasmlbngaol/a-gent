package id.andreasmlbngaol.agent.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import id.andreasmlbngaol.agent.getPlatform
import id.andreasmlbngaol.agent.ui.components.AgentBrandMark
import id.andreasmlbngaol.agent.ui.components.ThemeToggleButton
import id.andreasmlbngaol.agent.ui.theme.ThemeMode

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PairingScreen(
    themeMode: ThemeMode,
    onToggleTheme: () -> Unit,
    isPairing: Boolean,
    errorMessage: String?,
    onPair: (serverUrl: String, code: String, deviceName: String, totpCode: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var serverUrl by remember { mutableStateOf("") }
    var pairCode by remember { mutableStateOf("") }
    var deviceName by remember { mutableStateOf(getPlatform().name) }
    var totpCode by remember { mutableStateOf("") }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
            // Subtle Studio-inspired expressive background shapes.
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 56.dp, y = (-32).dp)
                    .size(210.dp, 320.dp)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin.Center
                        rotationZ = 34f
                    }
                    .background(
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                        CircleShape,
                    ),
            )

            ThemeToggleButton(
                themeMode = themeMode,
                onToggle = onToggleTheme,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(28.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            AgentBrandMark(size = 54.dp)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "AGent",
                                    style = MaterialTheme.typography.headlineSmallEmphasized,
                                )
                                Text(
                                    text = "Pair this device with your VPS agent",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        OutlinedTextField(
                            value = serverUrl,
                            onValueChange = { serverUrl = it },
                            label = { Text("Server URL") },
                            placeholder = { Text("https://your-server.example.com") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.large,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Next,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = pairCode,
                            onValueChange = { pairCode = it.uppercase() },
                            label = { Text("Pairing Code") },
                            placeholder = { Text("XXXX-XXXX-XXXX") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.large,
                            textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                imeAction = ImeAction.Next,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = deviceName,
                            onValueChange = { deviceName = it },
                            label = { Text("Device Name") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.large,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = totpCode,
                            onValueChange = { totpCode = it.filter(Char::isDigit).take(6) },
                            label = { Text("2FA TOTP Code (if enabled)") },
                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                            singleLine = true,
                            shape = MaterialTheme.shapes.large,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        if (!errorMessage.isNullOrBlank()) {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = errorMessage,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                        }

                        Button(
                            onClick = {
                                onPair(
                                    serverUrl,
                                    pairCode,
                                    deviceName,
                                    totpCode.takeIf { it.isNotBlank() },
                                )
                            },
                            shapes = ButtonDefaults.shapes(),
                            enabled = !isPairing &&
                                serverUrl.isNotBlank() &&
                                pairCode.trim().length >= 8 &&
                                deviceName.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                        ) {
                            if (isPairing) {
                                LoadingIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                            Text(
                                text = if (isPairing) "Pairing…" else "Pair Device",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }

                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Issue a one-time code on your server:\n" +
                                    "AGENT_DB_PATH=/path/to/agent-api.db ./agent-api pair",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
