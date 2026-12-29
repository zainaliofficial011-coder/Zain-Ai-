package com.example

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AssistantPrefs
import com.example.ui.ZainTab
import com.example.ui.ZainUiState
import com.example.ui.ZainViewModel
import com.example.ui.screens.ChatMemoryScreen
import com.example.ui.screens.ControlsScreen
import com.example.ui.screens.OrbHomeScreen
import com.example.ui.screens.VoiceSettingsScreen
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.PorcelainBg
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SapphireCyan
import com.example.ui.theme.SapphireLight
import com.example.ui.theme.ZainVoiceAITheme
import com.example.voice.AssistantDeviceAdminReceiver
import com.example.voice.AssistantForegroundService
import com.example.voice.GeminiLiveCallService
import com.example.voice.OverlayOrbService

class MainActivity : ComponentActivity() {

    private val viewModel: ZainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                PorcelainBg.toArgb(),
                PorcelainBg.toArgb()
            ),
            navigationBarStyle = SystemBarStyle.light(
                PureWhite.toArgb(),
                PureWhite.toArgb()
            )
        )

        setContent {
            ZainVoiceAITheme {
                ZainAppRoot(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSystemStatus()
    }
}

@Composable
private fun ZainAppRoot(viewModel: ZainViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val requiredPermissions = buildList {
        add(Manifest.permission.RECORD_AUDIO)
        add(Manifest.permission.CALL_PHONE)
        add(Manifest.permission.SEND_SMS)
        add(Manifest.permission.READ_CONTACTS)
        add(Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }.toTypedArray()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshSystemStatus()
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            viewModel.handleCommand(spoken, silent = uiState.isSilentModeActive)
        } else {
            viewModel.resetOrbIdle()
        }
    }

    fun startVoice(silent: Boolean) {
        val hasMic = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            permissionLauncher.launch(requiredPermissions)
            Toast.makeText(context, "Mic permission allow karein", Toast.LENGTH_SHORT).show()
            return
        }
        viewModel.stopVoice()
        viewModel.setSilentMode(silent)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-PK")
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                if (silent) "Silent Mode — Sirf kaam bolen..." else "Apna command ya baat bolein..."
            )
        }
        try {
            voiceLauncher.launch(intent)
        } catch (_: Exception) {
            viewModel.resetOrbIdle()
            Toast.makeText(context, "Speech recognizer available nahi hai.", Toast.LENGTH_SHORT).show()
        }
    }

    fun toggleFloatingOrb() {
        if (!Settings.canDrawOverlays(context)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            context.startActivity(intent)
            Toast.makeText(
                context,
                "Floating Orb ke liye 'Allow display over other apps' ON karein",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        val hasMic = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            permissionLauncher.launch(requiredPermissions)
            return
        }
        if (OverlayOrbService.isShowing) {
            context.stopService(Intent(context, OverlayOrbService::class.java))
        } else {
            ContextCompat.startForegroundService(context, Intent(context, OverlayOrbService::class.java))
        }
        viewModel.refreshSystemStatus()
    }

    fun toggleAlwaysOn() {
        val prefs = context.getSharedPreferences(AssistantPrefs.NAME, Context.MODE_PRIVATE)
        if (AssistantForegroundService.isRunning) {
            prefs.edit().putBoolean(AssistantPrefs.KEY_ALWAYS_ON, false).apply()
            context.stopService(Intent(context, AssistantForegroundService::class.java))
        } else {
            val hasMic = ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasMic) {
                permissionLauncher.launch(requiredPermissions)
                return
            }
            prefs.edit().putBoolean(AssistantPrefs.KEY_ALWAYS_ON, true).apply()
            ContextCompat.startForegroundService(
                context,
                Intent(context, AssistantForegroundService::class.java)
            )
        }
        viewModel.refreshSystemStatus()
    }

    fun toggleGeminiLiveCall() {
        if (uiState.liveCallStatus.isActive) {
            context.startService(
                Intent(context, GeminiLiveCallService::class.java)
                    .setAction(GeminiLiveCallService.ACTION_STOP)
            )
            return
        }
        val hasMic = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            permissionLauncher.launch(requiredPermissions)
            return
        }
        if (uiState.provider != com.example.ai.AiProvider.GOOGLE_AI_STUDIO || uiState.apiKey.isBlank()) {
            Toast.makeText(
                context,
                "Gemini Live ke liye Google AI Studio provider aur saved API key chahiye.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        viewModel.stopVoice()
        context.getSharedPreferences(AssistantPrefs.NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(AssistantPrefs.KEY_ALWAYS_ON, false)
            .apply()
        context.stopService(Intent(context, AssistantForegroundService::class.java))
        context.stopService(Intent(context, OverlayOrbService::class.java))
        ContextCompat.startForegroundService(
            context,
            Intent(context, GeminiLiveCallService::class.java)
        )
    }

    fun openAccessibility() {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        Toast.makeText(context, "List mein 'Zain Voice AI' ON karein", Toast.LENGTH_LONG).show()
    }

    fun openDeviceAdmin() {
        val comp = ComponentName(context, AssistantDeviceAdminReceiver::class.java)
        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, comp)
            putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, context.getString(R.string.device_admin_explanation))
        }
        context.startActivity(intent)
    }

    BackHandler(enabled = uiState.selectedTab != ZainTab.ORB) {
        viewModel.selectTab(ZainTab.ORB)
    }

    val navItems = listOf(
        Triple(ZainTab.ORB, stringResource(R.string.tab_home), Pair(Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq)),
        Triple(ZainTab.CHAT, stringResource(R.string.tab_chat), Pair(Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline)),
        Triple(ZainTab.CONTROLS, stringResource(R.string.tab_controls), Pair(Icons.Rounded.Tune, Icons.Outlined.Tune)),
        Triple(ZainTab.VOICE, stringResource(R.string.tab_voice), Pair(Icons.Rounded.RecordVoiceOver, Icons.Outlined.RecordVoiceOver))
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(PorcelainBg)
    ) {
        val useRail = maxWidth >= 600.dp

        if (useRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                NavigationRail(
                    containerColor = PureWhite,
                    contentColor = SapphireCyan
                ) {
                    navItems.forEach { (tab, label, icons) ->
                        val selected = uiState.selectedTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(tab) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) icons.first else icons.second,
                                    contentDescription = label
                                )
                            },
                            label = { Text(label) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = SapphireCyan,
                                selectedTextColor = SapphireCyan,
                                unselectedIconColor = InkSecondary,
                                unselectedTextColor = InkSecondary,
                                indicatorColor = SapphireLight
                            )
                        )
                    }
                }
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    ZainTabContent(
                        uiState = uiState,
                        viewModel = viewModel,
                        onStartVoice = ::startVoice,
                        onToggleOrb = ::toggleFloatingOrb,
                        onToggleAlwaysOn = ::toggleAlwaysOn,
                        onToggleGeminiLiveCall = ::toggleGeminiLiveCall,
                        onOpenAccessibility = ::openAccessibility,
                        onOpenDeviceAdmin = ::openDeviceAdmin,
                        onRequestPermissions = { permissionLauncher.launch(requiredPermissions) },
                        modifier = Modifier.widthIn(max = 640.dp)
                    )
                }
            }
        } else {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        containerColor = PureWhite,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        navItems.forEach { (tab, label, icons) ->
                            val selected = uiState.selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = SapphireCyan,
                                    selectedTextColor = SapphireCyan,
                                    unselectedIconColor = InkSecondary,
                                    unselectedTextColor = InkSecondary,
                                    indicatorColor = SapphireLight
                                )
                            )
                        }
                    }
                }
            ) { innerPadding ->
                ZainTabContent(
                    uiState = uiState,
                    viewModel = viewModel,
                    onStartVoice = ::startVoice,
                    onToggleOrb = ::toggleFloatingOrb,
                    onToggleAlwaysOn = ::toggleAlwaysOn,
                    onToggleGeminiLiveCall = ::toggleGeminiLiveCall,
                    onOpenAccessibility = ::openAccessibility,
                    onOpenDeviceAdmin = ::openDeviceAdmin,
                    onRequestPermissions = { permissionLauncher.launch(requiredPermissions) },
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }
}

@Composable
private fun ZainTabContent(
    uiState: ZainUiState,
    viewModel: ZainViewModel,
    onStartVoice: (Boolean) -> Unit,
    onToggleOrb: () -> Unit,
    onToggleAlwaysOn: () -> Unit,
    onToggleGeminiLiveCall: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenDeviceAdmin: () -> Unit,
    onRequestPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (uiState.selectedTab) {
        ZainTab.ORB -> OrbHomeScreen(
            uiState = uiState,
            onTapOrb = { onStartVoice(false) },
            onLongPressOrb = { onStartVoice(true) },
            onToggleFloatingOrb = onToggleOrb,
            onMuteVoice = viewModel::stopVoice,
            onSendCommand = viewModel::handleCommand,
            onSaveQuickSetup = { p, k, u, m -> viewModel.saveAiConfiguration(p, k, u, m) },
            onSkipSetup = viewModel::skipInitialSetup,
            onOpenVoiceSetup = { viewModel.selectTab(ZainTab.VOICE) },
            onOpenControls = { viewModel.selectTab(ZainTab.CONTROLS) },
            onDismissError = viewModel::dismissError,
            modifier = modifier
        )

        ZainTab.CHAT -> ChatMemoryScreen(
            uiState = uiState,
            onSendCommand = viewModel::handleCommand,
            onAddFact = viewModel::saveMemoryFact,
            onDeleteFact = viewModel::removeMemoryFact,
            onClearAll = viewModel::clearAllMemory,
            modifier = modifier
        )

        ZainTab.CONTROLS -> ControlsScreen(
            uiState = uiState,
            onToggleOrb = onToggleOrb,
            onToggleAlwaysOn = onToggleAlwaysOn,
            onOpenAccessibility = onOpenAccessibility,
            onOpenDeviceAdmin = onOpenDeviceAdmin,
            onRequestPermissions = onRequestPermissions,
            modifier = modifier
        )

        ZainTab.VOICE -> VoiceSettingsScreen(
            uiState = uiState,
            onSelectProvider = viewModel::selectProviderPreset,
            onSaveAiConfig = viewModel::saveAiConfiguration,
            onTestConnection = viewModel::testAiConnection,
            onToggleAiVoice = viewModel::setUseAiVoice,
            onSelectVoice = viewModel::selectMaleVoice,
            onTestVoice = viewModel::testMaleVoice,
            onStopVoice = viewModel::stopVoice,
            onToggleGeminiLiveCall = onToggleGeminiLiveCall,
            modifier = modifier
        )
    }
}
