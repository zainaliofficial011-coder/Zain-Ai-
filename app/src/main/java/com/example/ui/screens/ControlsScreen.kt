package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SwipeRight
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.ZainUiState
import com.example.ui.theme.AmberSilent
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SapphireCyan

@Composable
fun ControlsScreen(
    uiState: ZainUiState,
    onToggleOrb: () -> Unit,
    onToggleAlwaysOn: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenDeviceAdmin: () -> Unit,
    onRequestPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Controls & Setup",
            style = MaterialTheme.typography.headlineMedium,
            color = InkPrimary
        )
        Text(
            text = "Floating orb, 24/7 Hey Zain aur phone control yahan se enable karein.",
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary
        )

        Spacer(modifier = Modifier.height(2.dp))

        ControlActionCard(
            icon = Icons.Rounded.BubbleChart,
            accent = SapphireCyan,
            title = "Floating AI Orb",
            subtitle = if (uiState.status.overlayGranted) {
                if (uiState.status.orbShowing) "Active on screen • Tap to hide" else "Ready • Tap to show on screen"
            } else {
                "Permission needed: Display over other apps"
            },
            badgeText = if (uiState.status.orbShowing) "ACTIVE" else if (uiState.status.overlayGranted) "READY" else "SETUP",
            badgeColor = if (uiState.status.orbShowing) EmeraldActive else if (uiState.status.overlayGranted) SapphireCyan else AmberSilent,
            onClick = onToggleOrb,
            testTag = "control_orb_card"
        )

        ControlActionCard(
            icon = Icons.Rounded.Hearing,
            accent = ElectricIndigo,
            title = "24/7 Hey Zain Listener",
            subtitle = if (uiState.status.alwaysOnRunning) {
                "Background mic listening for 'Hey Zain'"
            } else {
                "Hands-free wake word service"
            },
            badgeText = if (uiState.status.alwaysOnRunning) "ON" else "OFF",
            badgeColor = if (uiState.status.alwaysOnRunning) EmeraldActive else InkSecondary,
            onClick = onToggleAlwaysOn,
            testTag = "control_247_card"
        )

        ControlActionCard(
            icon = Icons.Rounded.AccessibilityNew,
            accent = SapphireCyan,
            title = "Screen Control",
            subtitle = "Scroll, click, type, back, home & WhatsApp Send automation",
            badgeText = if (uiState.status.accessibilityEnabled) "ON" else "OFF",
            badgeColor = if (uiState.status.accessibilityEnabled) EmeraldActive else AmberSilent,
            onClick = onOpenAccessibility,
            testTag = "control_accessibility_card"
        )

        ControlActionCard(
            icon = Icons.Rounded.AdminPanelSettings,
            accent = ElectricIndigo,
            title = "2nd Admin Screen Lock",
            subtitle = "Allow Zain to lock the screen instantly on voice command",
            badgeText = if (uiState.status.adminActive) "ON" else "OFF",
            badgeColor = if (uiState.status.adminActive) EmeraldActive else InkSecondary,
            onClick = onOpenDeviceAdmin,
            testTag = "control_admin_card"
        )

        ControlActionCard(
            icon = Icons.Rounded.Security,
            accent = EmeraldActive,
            title = "Core Permissions",
            subtitle = "Mic, Phone Calls, SMS, Contacts, Camera & Notifications",
            badgeText = if (uiState.status.micGranted) "GRANTED" else "ALLOW",
            badgeColor = if (uiState.status.micGranted) EmeraldActive else AmberSilent,
            onClick = onRequestPermissions,
            testTag = "control_permissions_card"
        )

        Spacer(modifier = Modifier.height(6.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = PureWhite,
            border = BorderStroke(1.dp, HairlineBorder)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "FLOATING ORB GESTURES",
                    style = MaterialTheme.typography.labelSmall,
                    color = SapphireCyan
                )
                GestureRow(
                    icon = Icons.Rounded.TouchApp,
                    color = SapphireCyan,
                    title = "Single Tap — Talk & Act",
                    detail = "Sunta hai, kaam karta hai, aur male voice mein jawab deta hai."
                )
                GestureRow(
                    icon = Icons.Rounded.VolumeOff,
                    color = AmberSilent,
                    title = "Long Press — Silent Action",
                    detail = "Vibration + amber glow. Sirf kaam karega aur bilkul chup rahega."
                )
                GestureRow(
                    icon = Icons.Rounded.SwipeRight,
                    color = ElectricIndigo,
                    title = "Drag & Snap",
                    detail = "Screen par kahin bhi drag karein, kinare par khud chipak jayega."
                )
            }
        }
    }
}

@Composable
private fun ControlActionCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    badgeText: String,
    badgeColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = MaterialTheme.shapes.large,
        color = PureWhite,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = badgeColor.copy(alpha = 0.12f)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = InkSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun GestureRow(
    icon: ImageVector,
    color: Color,
    title: String,
    detail: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = InkPrimary
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )
        }
    }
}
