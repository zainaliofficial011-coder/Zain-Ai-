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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.OrbVisualState
import com.example.ui.ZainUiState
import com.example.ui.components.ZainOrbCanvas
import com.example.ui.theme.CardSlate
import com.example.ui.theme.CardSlateHigh
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonIndigo
import com.example.ui.theme.NeonRose
import com.example.ui.theme.OnNeonDark
import com.example.ui.theme.StrokeSubtle
import com.example.ui.theme.TextSecondary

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
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ZAIN AI",
                    style = MaterialTheme.typography.headlineMedium,
                    color = NeonCyan
                )
                Text(
                    text = if (uiState.useAiVoice) {
                        "Male Voice: ${uiState.selectedMaleVoice} · Free Tier"
                    } else {
                        "Offline Deep Male Voice"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = CardSlateHigh,
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "FREE AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan
                    )
                }
            }
        }

        // Live Status Chips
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

        // Error Banner (transparent AI error surfacing)
        AnimatedVisibility(visible = uiState.lastError != null) {
            uiState.lastError?.let { error ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = NeonRose.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, NeonRose.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissError) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss error",
                                tint = NeonRose,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Hero Orb Stage
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = CardSlate.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, StrokeSubtle)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                NeonCyan.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(vertical = 20.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val stateLabel = when (uiState.orbState) {
                    OrbVisualState.IDLE -> "TAP: BAAT + KAAM  •  HOLD: SILENT KAAM"
                    OrbVisualState.LISTENING_TALK -> "SUN RAHA HOON (TALK & ACT)..."
                    OrbVisualState.LISTENING_SILENT -> "SILENT MODE — SIRF KAAM KAREGA"
                    OrbVisualState.THINKING -> "SOCH RAHA HOON..."
                    OrbVisualState.SPEAKING -> if (uiState.lastUsedAiVoice == true) {
                        "BOL RAHA HOON (${uiState.selectedMaleVoice} AI VOICE)"
                    } else {
                        "BOL RAHA HOON (MALE VOICE)"
                    }
                }
                val stateColor = when (uiState.orbState) {
                    OrbVisualState.IDLE -> TextSecondary
                    OrbVisualState.LISTENING_TALK -> NeonRose
                    OrbVisualState.LISTENING_SILENT -> NeonAmber
                    OrbVisualState.THINKING -> NeonCyan
                    OrbVisualState.SPEAKING -> NeonEmerald
                }

                ZainOrbCanvas(
                    orbState = uiState.orbState,
                    onTap = onTapOrb,
                    onLongPress = onLongPressOrb,
                    size = 188.dp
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
                            containerColor = if (uiState.status.orbShowing) NeonAmber else NeonCyan,
                            contentColor = OnNeonDark
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BubbleChart,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.status.orbShowing) "Hide Floating Orb" else "Show Floating Orb",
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
                        border = BorderStroke(1.dp, StrokeSubtle)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeOff,
                            contentDescription = "Mute voice",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Mute",
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Latest Response Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = CardSlate,
            border = BorderStroke(1.dp, StrokeSubtle)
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
                        color = TextSecondary
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (uiState.isSilentModeActive) NeonAmber.copy(alpha = 0.16f) else NeonCyan.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = if (uiState.isSilentModeActive) "SILENT · ${uiState.lastActionType}" else uiState.lastActionType,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.isSilentModeActive) NeonAmber else NeonCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                if (uiState.lastCommand.isNotBlank()) {
                    Text(
                        text = uiState.lastCommand,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(StrokeSubtle)
                    )
                }

                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp)
                    )
                    Text(
                        text = uiState.lastReply,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Quick Roman Urdu Actions
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "QUICK ACTIONS",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(quickCommands) { item ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CardSlate,
                        border = BorderStroke(1.dp, StrokeSubtle),
                        modifier = Modifier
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
                                tint = NeonCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Type Command Bar with Silent Toggle
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = CardSlate,
            border = BorderStroke(1.dp, if (sendSilent) NeonAmber.copy(alpha = 0.6f) else StrokeSubtle)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { sendSilent = !sendSilent },
                    modifier = Modifier.testTag("silent_mode_toggle")
                ) {
                    Icon(
                        imageVector = if (sendSilent) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = if (sendSilent) "Silent mode on" else "Talk mode on",
                        tint = if (sendSilent) NeonAmber else NeonCyan,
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
                            color = TextSecondary,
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
                        cursorColor = NeonCyan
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
                            .background(if (sendSilent) NeonAmber else NeonCyan),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send command",
                            tint = OnNeonDark,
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
        color = if (active) NeonCyan.copy(alpha = 0.12f) else CardSlate,
        border = BorderStroke(1.dp, if (active) NeonCyan.copy(alpha = 0.5f) else StrokeSubtle)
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
                    .background(if (active) NeonEmerald else TextSecondary.copy(alpha = 0.5f))
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) NeonCyan else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
