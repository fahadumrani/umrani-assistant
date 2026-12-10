package com.umrani.assistant.ui.screens

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.umrani.assistant.notify.AssistantNotificationListener
import com.umrani.assistant.ui.components.GlassCard
import com.umrani.assistant.ui.components.ScreenTitle
import com.umrani.assistant.ui.components.SectionSpacer
import com.umrani.assistant.ui.components.StatusDot
import com.umrani.assistant.ui.theme.Palette
import kotlinx.coroutines.delay

private data class PermItem(
    val title: String,
    val subtitle: String,
    val granted: (Context) -> Boolean,
    val openSettings: (Context) -> Unit
)

@Composable
fun PermissionsScreen(nav: NavController) {
    val context = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) { delay(1500); tick++ }
    }
    fun runtime(perm: String): (Context) -> Boolean = { ctx ->
        ContextCompat.checkSelfPermission(ctx, perm) == PackageManager.PERMISSION_GRANTED
    }
    fun appSettings(ctx: Context) {
        ctx.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(android.net.Uri.parse("package:" + ctx.packageName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
    val items = listOf(
        PermItem("Microphone", "Hear your voice and wake phrase",
            runtime(Manifest.permission.RECORD_AUDIO), ::appSettings),
        PermItem("Phone calls", "Make, answer and end calls by voice",
            runtime(Manifest.permission.CALL_PHONE), ::appSettings),
        PermItem("Contacts", "Find people by name for calls and messages",
            runtime(Manifest.permission.READ_CONTACTS), ::appSettings),
        PermItem("SMS", "Send messages and SOS alerts",
            runtime(Manifest.permission.SEND_SMS), ::appSettings),
        PermItem("Location", "SOS location and weather",
            runtime(Manifest.permission.ACCESS_FINE_LOCATION), ::appSettings),
        PermItem("Notifications access", "Read and reply to notifications by voice",
            { ctx ->
                NotificationManagerCompat.getEnabledListenerPackages(ctx)
                    .contains(ctx.packageName)
            },
            { ctx ->
                ctx.startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }),
        PermItem("Accessibility", "Type your PIN after voice unlock, read the screen",
            { ctx ->
                val enabled = Settings.Secure.getString(
                    ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                ) ?: ""
                enabled.contains(ctx.packageName)
            },
            { ctx ->
                ctx.startActivity(
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }),
        PermItem("Modify system settings", "Change brightness by voice",
            { ctx -> Settings.System.canWrite(ctx) },
            { ctx ->
                ctx.startActivity(
                    Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
                        .setData(android.net.Uri.parse("package:" + ctx.packageName))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            })
    )
    Column(
        Modifier.fillMaxSize().background(Palette.Background)
            .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
    ) {
        ScreenTitle("Permissions") { nav.popBackStack() }
        Text(
            "Tap any row that is not granted to open the right settings page.",
            color = Palette.TextSecondary, fontSize = 14.sp
        )
        SectionSpacer()
        GlassCard(Modifier.fillMaxWidth()) {
            Column {
                items.forEach { item ->
                    val granted = remember(tick, item.title) { item.granted(context) }
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { if (!granted) item.openSettings(context) }
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusDot(granted)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.title, color = Palette.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                            Text(item.subtitle, color = Palette.TextSecondary, fontSize = 13.sp)
                        }
                        Text(
                            if (granted) "Granted" else "Pending",
                            color = if (granted) Palette.Green else Palette.Orange,
                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
