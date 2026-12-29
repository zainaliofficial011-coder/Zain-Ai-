package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AiProvider
import com.example.ai.OrbVisualState
import com.example.ui.ZainUiState
import com.example.ui.components.ZainOrbCanvas
import com.example.ui.theme.AmberSilent
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OnAccentWhite
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoseListening
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.SapphireCyan
import com.example.ui.theme.SapphireLight
import com.example.ui.theme.SoftSurface

private data class QuickCommand(
    val label: String,
    val command: String,
    val icon: ImageVector
)

private val quickCommands = listOf(
    QuickCommand("Torch ON", "flashlight on", Icons.Rounded.FlashlightOn),
    QuickCommand("Selfie", "selfie lo", Icons.Rounded.PhotoCamera),
    QuickCommand("YouTube", "youtube kholo", Icons.Rounded.PlayArrow),
    QuickCommand("Vol +", "volume up", Icons.Rounded.VolumeUp),
    QuickCommand("Memory", "kya yaad hai", Icons.Rounded.Psychology),
    QuickCommand("Lock", "screen lock", Icons.Rounded.Lock)
)

@Composable
fun OrbHomeScreen(
    uiState: ZainUiState,
    onTapOrb: () -> Unit,
    onLongPressOrb: () -> Unit,
    onToggleFloatingOrb: () -> Unit,
    onMuteVoice: () -> Unit,
    onSendCommand: (String, Boolean) -> Unit,
    onSaveQuickSetup: (AiProvider, String, String, String) -> Unit,
    onSkipSetup: () -> Unit,
    onOpenVoiceSetup: () -> Unit,
    onOpenControls: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    var sendSilent by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ZAIN AI",
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkPrimary
                )
                Text(
                    text = "${uiState.provider.title} · ${uiState.selectedMaleVoice} Male Voice",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (uiState.apiKey.isNotBlank()) EmeraldSoft else SapphireLight,
                border = BorderStroke(
                    1.dp,
                    if (uiState.apiKey.isNotBlank()) EmeraldActive.copy(alpha = 0.4f) else SapphireCyan.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onOpenVoiceSetup)
                    .testTag("header_api_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = if (uiState.apiKey.isNotBlank()) EmeraldActive else SapphireCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (uiState.apiKey.isNotBlank()) "API READY" else "SETUP API",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.apiKey.isNotBlank()) EmeraldActive else SapphireCyan
                    )
                }
            }
        }

        AnimatedVisibility(visible = !uiState.setupDone) {
            InAppSetupCard(
                initialProvider = uiState.provider,
                initialKey = uiState.apiKey,
                onSave = onSaveQuickSetup,
                onSkip = onSkipSetup
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusPill(
                label = "Control",
                active = uiState.status.accessibilityEnabled,
                onClick = onOpenControls,
                modifier = Modifier.weight(1f)
            )
            StatusPill(
                label = "Admin",
                active = uiState.status.adminActive,
                onClick = onOpenControls,
                modifier = Modifier.weight(1f)
            )
            StatusPill(
                label = "Orb",
                active = uiState.status.orbShowing,
                onClick = onToggleFloatingOrb,
                modifier = Modifier.weight(1f)
            )
            StatusPill(
                label = "24/7",
                active = uiState.status.alwaysOnRunning,
                onClick = onOpenControls,
                modifier = Modifier.weight(1f)
            )
        }

        AnimatedVisibility(visible = uiState.lastError != null) {
            uiState.lastError?.let { error ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = RoseSoft,
                    border = BorderStroke(1.dp, RoseListening.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = InkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissError) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss error",
                                tint = RoseListening,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = PureWhite,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, HairlineBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                SapphireCyan.copy(alpha = 0.06f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(vertical = 18.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val stateLabel = when (uiState.orbState) {
                    OrbVisualState.IDLE -> "TAP: BAAT + KAAM  •  HOLD: SILENT KAAM"
                    OrbVisualState.LISTENING_TALK -> "SUN RAHA HOON (TALK & ACT)..."
                    OrbVisualState.LISTENING_SILENT -> "SILENT MODE — SIRF KAAM KAREGA"
                    OrbVisualState.THINKING -> "SOCH RAHA HOON..."
                    OrbVisualState.SPEAKING -> if (uiState.lastUsedAiVoice == true) {
                        "BOL RAHA HOON (${uiState.selectedMaleVoice} AI VOCAL)"
                    } else {
                        "BOL RAHA HOON (FREE MALE VOICE)"
                    }
                }
                val stateColor = when (uiState.orbState) {
                    OrbVisualState.IDLE -> InkSecondary
                    OrbVisualState.LISTENING_TALK -> RoseListening
                    OrbVisualState.LISTENING_SILENT -> AmberSilent
                    OrbVisualState.THINKING -> SapphireCyan
                    OrbVisualState.SPEAKING -> EmeraldActive
                }

                ZainOrbCanvas(
                    orbState = uiState.orbState,
                    onTap = onTapOrb,
                    onLongPress = onLongPressOrb,
                    size = 182.dp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = stateLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = stateColor
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onToggleFloatingOrb,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("toggle_floating_orb_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (uiState.status.orbShowing) AmberSilent else SapphireCyan,
                            contentColor = OnAccentWhite
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BubbleChart,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.status.orbShowing) "Hide Orb" else "Show Orb",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onMuteVoice,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("mute_voice_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, HairlineBorder)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeOff,
                            contentDescription = "Mute voice",
                            tint = InkPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Mute", color = InkPrimary)
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = PureWhite,
            shadowElevation = 1.dp,
            border = BorderStroke(1.dp, HairlineBorder)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (uiState.lastCommand.isBlank()) "ZAIN READY" else "AAPNE KAHA",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (uiState.isSilentModeActive) AmberSoft else SapphireLight
                    ) {
                        Text(
                            text = if (uiState.isSilentModeActive) "SILENT · ${uiState.lastActionType}" else uiState.lastActionType,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.isSilentModeActive) AmberSilent else SapphireCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                if (uiState.lastCommand.isNotBlank()) {
                    Text(
                        text = uiState.lastCommand,
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkPrimary
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(HairlineBorder)
                    )
                }

                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = SapphireCyan,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp)
                    )
                    Text(
                        text = uiState.lastReply,
                        style = MaterialTheme.typography.bodyLarge,
                        color = InkPrimary
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "QUICK ACTIONS",
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(quickCommands) { item ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PureWhite,
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable { onSendCommand(item.command, sendSilent) }
                            .testTag("quick_cmd_${item.label.lowercase().replace(" ", "_")}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = SapphireCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = InkPrimary
                            )
                        }
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = PureWhite,
            shadowElevation = 1.dp,
            border = BorderStroke(1.dp, if (sendSilent) AmberSilent.copy(alpha = 0.65f) else HairlineBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { sendSilent = !sendSilent },
                    modifier = Modifier.testTag("silent_mode_toggle")
                ) {
                    Icon(
                        imageVector = if (sendSilent) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = if (sendSilent) "Silent mode on" else "Talk mode on",
                        tint = if (sendSilent) AmberSilent else SapphireCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_command_input"),
                    placeholder = {
                        Text(
                            text = if (sendSilent) "Silent command likho..." else "Kuch bolo ya command likho...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        cursorColor = SapphireCyan,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (inputText.isNotBlank()) {
                                onSendCommand(inputText, sendSilent)
                                inputText = ""
                            }
                        }
                    )
                )

                IconButton(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            onSendCommand(inputText, sendSilent)
                            inputText = ""
                        }
                    },
                    modifier = Modifier.testTag("home_send_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (sendSilent) AmberSilent else SapphireCyan),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send command",
                            tint = OnAccentWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun InAppSetupCard(
    initialProvider: AiProvider,
    initialKey: String,
    onSave: (AiProvider, String, String, String) -> Unit,
    onSkip: () -> Unit
) {
    var provider by rememberSaveable { mutableStateOf(initialProvider) }
    var apiKey by rememberSaveable { mutableStateOf(initialKey) }
    var showKey by rememberSaveable { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = PureWhite,
        shadowElevation = 2.dp,
        border = BorderStroke(1.5.dp, SapphireCyan.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Quick AI Setup",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
                TextButton(onClick = onSkip) {
                    Text("Skip (Offline)", color = InkSecondary)
                }
            }

            Text(
                text = "Google AI Studio ya Groq chuno — default Base URL khud lag jayega, bas apni API key lagao.",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(AiProvider.GOOGLE_AI_STUDIO, AiProvider.GROQ).forEach { p ->
                    val selected = provider == p
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { provider = p },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) SapphireLight else SoftSurface,
                        border = BorderStroke(1.dp, if (selected) SapphireCyan else HairlineBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = p.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) SapphireCyan else InkPrimary
                            )
                        }
                    }
                }
            }

            Text(
                text = "Base URL: ${provider.defaultBaseUrl}",
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_api_key_input"),
                label = { Text(provider.keyHint) },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle key visibility",
                            tint = InkSecondary
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SapphireCyan,
                    unfocusedBorderColor = HairlineBorder,
                    focusedTextColor = InkPrimary,
                    unfocusedTextColor = InkPrimary
                )
            )

            Button(
                onClick = {
                    onSave(provider, apiKey, provider.defaultBaseUrl, provider.defaultModel)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("setup_save_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SapphireCyan,
                    contentColor = OnAccentWhite
                )
            ) {
                Text("Save & Start Zain AI", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun StatusPill(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (active) SapphireLight else PureWhite,
        border = BorderStroke(1.dp, if (active) SapphireCyan.copy(alpha = 0.5f) else HairlineBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (active) EmeraldActive else InkSecondary.copy(alpha = 0.35f))
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) SapphireCyan else InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
