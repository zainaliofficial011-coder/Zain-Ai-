package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AiProvider
import com.example.ai.OrbVisualState
import com.example.ai.VoiceProfiles
import com.example.voice.GeminiLiveCallStatus
import com.example.ui.ZainUiState
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OnAccentWhite
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SapphireCyan
import com.example.ui.theme.SapphireLight
import com.example.ui.theme.SoftSurface

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceSettingsScreen(
    uiState: ZainUiState,
    onSelectProvider: (AiProvider) -> Unit,
    onSaveAiConfig: (AiProvider, String, String, String, String) -> Unit,
    onTestConnection: () -> Unit,
    onToggleAiVoice: (Boolean) -> Unit,
    onSelectVoice: (String) -> Unit,
    onTestVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onToggleGeminiLiveCall: () -> Unit,
    modifier: Modifier = Modifier
) {
    var apiKeyDraft by rememberSaveable { mutableStateOf(uiState.apiKey) }
    var baseUrlDraft by rememberSaveable { mutableStateOf(uiState.baseUrl) }
    var modelDraft by rememberSaveable { mutableStateOf(uiState.model) }
    var ttsModelDraft by rememberSaveable { mutableStateOf(uiState.ttsModel) }
    var showKey by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.provider, uiState.baseUrl, uiState.model) {
        baseUrlDraft = uiState.baseUrl
        modelDraft = uiState.model
    }
    LaunchedEffect(uiState.apiKey) {
        if (apiKeyDraft.isBlank() && uiState.apiKey.isNotBlank()) {
            apiKeyDraft = uiState.apiKey
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "AI & Free Voice",
            style = MaterialTheme.typography.headlineMedium,
            color = InkPrimary
        )
        Text(
            text = "Google AI Studio ya Groq ka default Base URL select karein aur apni key lagayein. Free offline deep male voice hamesha available hai.",
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = PureWhite,
            shadowElevation = 1.dp,
            border = BorderStroke(1.dp, HairlineBorder)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "AI PROVIDER (DEFAULT BASE URL)",
                    style = MaterialTheme.typography.labelSmall,
                    color = SapphireCyan
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiProvider.entries.forEach { provider ->
                        val selected = uiState.provider == provider
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable {
                                    onSelectProvider(provider)
                                    baseUrlDraft = provider.defaultBaseUrl
                                    modelDraft = provider.defaultModel
                                }
                                .testTag("provider_${provider.name.lowercase()}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) SapphireLight else SoftSurface,
                            border = BorderStroke(1.dp, if (selected) SapphireCyan else HairlineBorder)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            ) {
                                Text(
                                    text = provider.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) SapphireCyan else InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Text(
                    text = uiState.provider.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )

                OutlinedTextField(
                    value = apiKeyDraft,
                    onValueChange = { apiKeyDraft = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_api_key_input"),
                    label = { Text(uiState.provider.keyHint) },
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

                OutlinedTextField(
                    value = baseUrlDraft,
                    onValueChange = { baseUrlDraft = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_base_url_input"),
                    label = { Text("Base URL") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SapphireCyan,
                        unfocusedBorderColor = HairlineBorder,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary
                    )
                )

                OutlinedTextField(
                    value = modelDraft,
                    onValueChange = { modelDraft = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_model_input"),
                    label = { Text("Model ID") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SapphireCyan,
                        unfocusedBorderColor = HairlineBorder,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary
                    )
                )

                if (uiState.provider.suggestedModels.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.provider.suggestedModels.forEach { suggested ->
                            val active = modelDraft == suggested
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (active) SapphireLight else SoftSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (active) SapphireCyan else HairlineBorder
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { modelDraft = suggested }
                            ) {
                                Text(
                                    text = suggested,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) SapphireCyan else InkSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                if (uiState.provider == AiProvider.GOOGLE_AI_STUDIO) {
                    OutlinedTextField(
                        value = ttsModelDraft,
                        onValueChange = { ttsModelDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Free AI TTS Model (Gemini Audio)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SapphireCyan,
                            unfocusedBorderColor = HairlineBorder,
                            focusedTextColor = InkPrimary,
                            unfocusedTextColor = InkPrimary
                        )
                    )
                }

                uiState.setupNotice?.let { notice ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = SapphireLight,
                        border = BorderStroke(1.dp, SapphireCyan.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = InkPrimary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            onSaveAiConfig(
                                uiState.provider,
                                apiKeyDraft,
                                baseUrlDraft,
                                modelDraft,
                                ttsModelDraft
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_ai_config_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SapphireCyan,
                            contentColor = OnAccentWhite
                        )
                    ) {
                        Text("Save Setup", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            onSaveAiConfig(
                                uiState.provider,
                                apiKeyDraft,
                                baseUrlDraft,
                                modelDraft,
                                ttsModelDraft
                            )
                            onTestConnection()
                        },
                        enabled = !uiState.isTestingConnection,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("test_ai_connection_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, HairlineBorder)
                    ) {
                        Text(
                            text = if (uiState.isTestingConnection) "Testing..." else "Test AI",
                            color = InkPrimary
                        )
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Gemini Live Call",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
                Text(
                    text = "Gemini Live direct audio use karta hai—Android SpeechRecognizer ya purana TTS call mein use nahi hota. App background mein bhi chalegi; notification se call end karein.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                val callStatus = uiState.liveCallStatus
                if (callStatus.message.isNotBlank()) {
                    Text(
                        text = callStatus.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (callStatus.phase == GeminiLiveCallStatus.Phase.FAILED) {
                            InkPrimary
                        } else {
                            SapphireCyan
                        }
                    )
                }
                Button(
                    onClick = onToggleGeminiLiveCall,
                    enabled = callStatus.isActive ||
                        (uiState.provider == AiProvider.GOOGLE_AI_STUDIO && uiState.apiKey.isNotBlank()),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("gemini_live_call_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (callStatus.isActive) EmeraldActive else SapphireCyan,
                        contentColor = OnAccentWhite
                    )
                ) {
                    Icon(
                        imageVector = if (callStatus.isActive) Icons.Rounded.Stop else Icons.Rounded.RecordVoiceOver,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (callStatus.isActive) "End Gemini Live Call" else "Start Gemini Live Call",
                        fontWeight = FontWeight.Bold
                    )
                }
                if (uiState.provider != AiProvider.GOOGLE_AI_STUDIO || uiState.apiKey.isBlank()) {
                    Text(
                        text = "Google AI Studio select karke API key save karein.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SapphireLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RecordVoiceOver,
                            contentDescription = null,
                            tint = SapphireCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Free AI Male Vocal",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = "Gemini Free TTS (with Google key) + Free Offline Male TTS",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                    Switch(
                        checked = uiState.useAiVoice,
                        onCheckedChange = onToggleAiVoice,
                        modifier = Modifier.testTag("ai_voice_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OnAccentWhite,
                            checkedTrackColor = SapphireCyan
                        )
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onTestVoice,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("test_voice_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldActive,
                            contentColor = OnAccentWhite
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Test Free Male Voice", fontWeight = FontWeight.Bold)
                    }

                    if (uiState.orbState == OrbVisualState.SPEAKING) {
                        OutlinedButton(
                            onClick = onStopVoice,
                            modifier = Modifier.height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, HairlineBorder)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = "Stop playback",
                                tint = InkPrimary
                            )
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "SELECT MALE VOICE",
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            VoiceProfiles.maleVoices.forEach { profile ->
                val selected = uiState.selectedMaleVoice == profile.id
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectVoice(profile.id) }
                        .testTag("voice_profile_${profile.id.lowercase()}"),
                    shape = MaterialTheme.shapes.medium,
                    color = if (selected) SapphireLight else PureWhite,
                    border = BorderStroke(
                        1.dp,
                        if (selected) SapphireCyan else HairlineBorder
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (selected) SapphireCyan.copy(alpha = 0.16f) else SoftSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = if (selected) SapphireCyan else InkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                            Text(
                                text = profile.tone,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Selected",
                                tint = SapphireCyan,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}
