package com.example.ui.screens

/**
 * ZenMath Settings & Preferences
 *
 * Inspired by Shihabul Sakib's open-source ZenMath:
 * Repository: https://github.com/ShihabulSakib/zenmath
 * Original Creator: Shihabul Sakib
 */

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.PeriodicImportResult
import com.example.data.PeriodicMassDisplay
import com.example.data.PeriodicPreferences
import com.example.data.PeriodicProgressData
import com.example.domain.GameSettings
import com.example.domain.TolerancePreset
import com.example.notifications.NotificationScheduler
import com.example.ui.components.ZenSlider
import com.example.ui.components.ZenToggle
import com.example.ui.components.rememberKeypadHaptics
import com.example.ui.theme.ZenTheme

import android.app.TimePickerDialog
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import java.util.Calendar
import java.util.Locale

private val DEFAULT_TIME_SLOTS = listOf(
    Pair("08:00", "8AM"),
    Pair("12:00", "12PM"),
    Pair("15:00", "3PM"),
    Pair("18:00", "6PM"),
    Pair("20:00", "8PM")
)

private fun formatTimeChipLabel(timeStr: String): String {
    val parts = timeStr.split(":")
    if (parts.size != 2) return timeStr
    val h24 = parts[0].toIntOrNull() ?: return timeStr
    val m = parts[1].toIntOrNull() ?: return timeStr
    val amPm = if (h24 >= 12) "PM" else "AM"
    val h12 = when {
        h24 == 0 -> 12
        h24 > 12 -> h24 - 12
        else -> h24
    }
    return if (m == 0) "${h12}${amPm}" else String.format(Locale.US, "%d:%02d%s", h12, m, amPm)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: GameSettings,
    onSaveSettings: (GameSettings) -> Unit,
    onPreviewSound: () -> Unit = {},
    modifier: Modifier = Modifier,
    periodicProgress: PeriodicProgressData = PeriodicProgressData(),
    onUpdatePeriodicPrefs: ((PeriodicPreferences) -> PeriodicPreferences) -> Unit = {},
    onResetPeriodicProgress: () -> Unit = {},
    onExportPeriodicJson: () -> String = { "{}" },
    onImportPeriodicJson: (String) -> PeriodicImportResult = { PeriodicImportResult.Failure("Not supported") }
) {
    val colors = ZenTheme.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showPeriodicBackupDialog by remember { mutableStateOf(false) }
    var showPeriodicResetConfirm by remember { mutableStateOf(false) }
    var periodicBackupText by remember { mutableStateOf("") }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            onSaveSettings(settings.copy(notificationsEnabled = true))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !NotificationScheduler.canScheduleExactAlarms(context)) {
                try {
                    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                        data = Uri.parse("package:${context.packageName}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                } catch (_: Exception) {
                    // Fallback handled by banner in UI
                }
            }
        } else {
            Toast.makeText(context, "Notification permission was denied", Toast.LENGTH_SHORT).show()
            onSaveSettings(settings.copy(notificationsEnabled = false))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
            .testTag("settings_screen")
    ) {
        // Sticky Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Settings",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textMain,
                letterSpacing = (-0.5).sp
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Appearance Theme Card
            item {
                SectionHeader(title = "APPEARANCE")
                val cardShape = RoundedCornerShape(20.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.card)
                        .border(1.dp, colors.cardBorder, cardShape)
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(colors.primary.copy(alpha = 0.1f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (settings.isDarkTheme) Icons.Default.DarkMode else Icons.Default.LightMode,
                                    contentDescription = "Theme",
                                    tint = colors.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.padding(start = 12.dp)) {
                                Text(
                                    text = if (settings.isDarkTheme) "Zen Obsidian" else "PaperZen",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textMain
                                )
                                Text(
                                    text = if (settings.isDarkTheme) "Deep minimalist dark theme" else "Crisp paper-style light theme",
                                    fontSize = 11.sp,
                                    color = colors.textSecondary
                                )
                            }
                        }

                        ZenToggle(
                            checked = settings.isDarkTheme,
                            onCheckedChange = { onSaveSettings(settings.copy(isDarkTheme = it)) }
                        )
                    }
                }
            }

            // Gameplay Configuration
            item {
                SectionHeader(title = "GAMEPLAY")
                val cardShape = RoundedCornerShape(20.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.card)
                        .border(1.dp, colors.cardBorder, cardShape)
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        // Total questions slider
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Questions per session",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textMain
                                )
                                Text(
                                    text = "${settings.totalQuestions}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = colors.primary
                                )
                            }
                            ZenSlider(
                                value = settings.totalQuestions.toFloat(),
                                onValueChange = { onSaveSettings(settings.copy(totalQuestions = it.toInt())) },
                                valueRange = 1f..50f
                            )
                        }

                        // Time limit slider
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Time limit per question",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textMain
                                )
                                Text(
                                    text = "${settings.timeLimit}s",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = colors.primary
                                )
                            }
                            ZenSlider(
                                value = settings.timeLimit.toFloat(),
                                onValueChange = { onSaveSettings(settings.copy(timeLimit = it.toInt())) },
                                valueRange = 5f..60f
                            )
                        }

                        // Daily Goal Stepper
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Daily Goal (sessions)",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.textMain
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IconButton(
                                    onClick = { onSaveSettings(settings.copy(dailyGoal = maxOf(1, settings.dailyGoal - 1))) },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(colors.surface)
                                        .border(1.dp, colors.cardBorder, CircleShape)
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Decrease", tint = colors.textMain, modifier = Modifier.size(16.dp))
                                }

                                Text(
                                    text = settings.dailyGoal.toString(),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = colors.textMain,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )

                                IconButton(
                                    onClick = { onSaveSettings(settings.copy(dailyGoal = minOf(100, settings.dailyGoal + 1))) },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(colors.surface)
                                        .border(1.dp, colors.cardBorder, CircleShape)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Increase", tint = colors.textMain, modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        // Answer Tolerance Preset (Strict / Normal / Lenient)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Answer Tolerance Preset",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.textMain
                                    )
                                    Text(
                                        text = "Relative error: Strict 0.5%, Normal 1%, Lenient 2%",
                                        fontSize = 10.sp,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TolerancePreset.entries.forEach { preset ->
                                    val isSelected = settings.tolerancePreset == preset
                                    val pillShape = RoundedCornerShape(10.dp)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(pillShape)
                                            .background(if (isSelected) colors.primary else colors.surface)
                                            .border(1.dp, if (isSelected) colors.primary else colors.cardBorder, pillShape)
                                            .clickable { onSaveSettings(settings.copy(tolerancePreset = preset)) }
                                            .padding(vertical = 8.dp)
                                            .testTag("preset_${preset.key}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = preset.label,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) colors.onPrimary else colors.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Adaptive Difficulty & Streak
            item {
                SectionHeader(title = "ASSISTANCE & MOTIVATION")
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val cardShape = RoundedCornerShape(20.dp)

                    // Adaptive Difficulty toggle
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(colors.card)
                            .border(1.dp, colors.cardBorder, cardShape)
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary.copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                                }
                                Column(modifier = Modifier.padding(start = 12.dp, end = 8.dp)) {
                                    Text("Adaptive Difficulty", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.textMain)
                                    Text("Adjust difficulty up (≥ 85%) or down (< 50%)", fontSize = 11.sp, color = colors.textSecondary)
                                }
                            }
                            ZenToggle(
                                checked = settings.adaptiveDifficulty,
                                onCheckedChange = { onSaveSettings(settings.copy(adaptiveDifficulty = it)) }
                            )
                        }
                    }

                    // Solution Steps Card on Wrong/Timeout toggle
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(colors.card)
                            .border(1.dp, colors.cardBorder, cardShape)
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary.copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Bolt, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                                }
                                Column(modifier = Modifier.padding(start = 12.dp, end = 8.dp)) {
                                    Text("Pause on Wrong Answer", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.textMain)
                                    Text("Show step-by-step solution card until you tap Next", fontSize = 11.sp, color = colors.textSecondary)
                                }
                            }
                            ZenToggle(
                                checked = settings.requireManualNextOnWrong,
                                onCheckedChange = { onSaveSettings(settings.copy(requireManualNextOnWrong = it)) }
                            )
                        }
                    }

                    // Show Streak toggle
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(colors.card)
                            .border(1.dp, colors.cardBorder, cardShape)
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary.copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                                }
                                Column(modifier = Modifier.padding(start = 12.dp, end = 8.dp)) {
                                    Text("Show Streak Flame", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.textMain)
                                    Text("Display active streak during gameplay", fontSize = 11.sp, color = colors.textSecondary)
                                }
                            }
                            ZenToggle(
                                checked = settings.showStreak,
                                onCheckedChange = { onSaveSettings(settings.copy(showStreak = it)) }
                            )
                        }
                    }

                    // Haptic Keystrokes toggle
                    val keypadHaptics = rememberKeypadHaptics()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(colors.card)
                            .border(1.dp, colors.cardBorder, cardShape)
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary.copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Vibration, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                                }
                                Column(modifier = Modifier.padding(start = 12.dp, end = 8.dp)) {
                                    Text("Haptic Keystrokes", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.textMain)
                                    Text("Vibrate on keypad number and button presses", fontSize = 11.sp, color = colors.textSecondary)
                                }
                            }
                            ZenToggle(
                                checked = settings.hapticFeedback,
                                onCheckedChange = { enabled ->
                                    onSaveSettings(settings.copy(hapticFeedback = enabled))
                                    if (enabled) {
                                        keypadHaptics.performKeyPress(enabled = true)
                                    }
                                }
                            )
                        }
                    }

                    // Sound Effects toggle
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(colors.card)
                            .border(1.dp, colors.cardBorder, cardShape)
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary.copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (settings.soundEnabled) {
                                            Icons.AutoMirrored.Filled.VolumeUp
                                        } else {
                                            Icons.AutoMirrored.Filled.VolumeOff
                                        },
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.padding(start = 12.dp, end = 8.dp)) {
                                    Text("Sound Effects", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.textMain)
                                    Text("Play default chimes for keystrokes, answers, and session completion", fontSize = 11.sp, color = colors.textSecondary)
                                }
                            }
                            ZenToggle(
                                checked = settings.soundEnabled,
                                onCheckedChange = { enabled ->
                                    onSaveSettings(settings.copy(soundEnabled = enabled))
                                    if (enabled) {
                                        onPreviewSound()
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Daily Reminders
            item {
                SectionHeader(title = "DAILY PRACTICE REMINDERS")
                val cardShape = RoundedCornerShape(20.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.card)
                        .border(1.dp, colors.cardBorder, cardShape)
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary.copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (settings.notificationsEnabled) Icons.Default.NotificationsActive else Icons.Default.Notifications,
                                        contentDescription = "Notifications",
                                        tint = colors.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.padding(start = 12.dp)) {
                                    Text("Daily Reminder", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.textMain)
                                    Text("Native on-device habit reminders", fontSize = 11.sp, color = colors.textSecondary)
                                }
                            }

                            ZenToggle(
                                checked = settings.notificationsEnabled,
                                onCheckedChange = { enable ->
                                    if (enable) {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            onSaveSettings(settings.copy(notificationsEnabled = true))
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !NotificationScheduler.canScheduleExactAlarms(context)) {
                                                try {
                                                    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                                        data = Uri.parse("package:${context.packageName}")
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    }
                                                    context.startActivity(intent)
                                                } catch (_: Exception) {
                                                    // Fallback handled by banner in UI
                                                }
                                            }
                                        }
                                    } else {
                                        onSaveSettings(settings.copy(notificationsEnabled = false))
                                    }
                                }
                            )
                        }

                        if (settings.notificationsEnabled) {
                            val nextAlarmSummary = remember(settings.notificationTimes) {
                                NotificationScheduler.getNextAlarmSummary(settings.notificationTimes)
                            }
                            if (nextAlarmSummary != null) {
                                Text(
                                    text = "Next scheduled reminder: $nextAlarmSummary",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.primary
                                )
                            }

                            Text(
                                text = "REMINDER TIMES",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp,
                                color = colors.textSecondary.copy(alpha = 0.6f),
                                modifier = Modifier.padding(top = 4.dp)
                            )

                            // Preset Time slot chips
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DEFAULT_TIME_SLOTS.forEach { (timeVal, timeLabel) ->
                                    val isSelected = settings.notificationTimes.contains(timeVal)
                                    val chipShape = RoundedCornerShape(10.dp)

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(chipShape)
                                            .background(if (isSelected) colors.primary else colors.surface)
                                            .border(1.dp, if (isSelected) colors.primary else colors.cardBorder, chipShape)
                                            .clickable {
                                                val updated = settings.notificationTimes.toMutableSet()
                                                if (isSelected) updated.remove(timeVal) else updated.add(timeVal)
                                                onSaveSettings(settings.copy(notificationTimes = updated))
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = timeLabel,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) colors.onPrimary else colors.textSecondary
                                        )
                                    }
                                }
                            }

                            // Custom time slots + Add Custom Time chip
                            val customTimes = settings.notificationTimes
                                .filter { time -> DEFAULT_TIME_SLOTS.none { it.first == time } }
                                .sorted()

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                customTimes.forEach { customTime ->
                                    val chipShape = RoundedCornerShape(10.dp)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .clip(chipShape)
                                            .background(colors.primary)
                                            .border(1.dp, colors.primary, chipShape)
                                            .clickable {
                                                val updated = settings.notificationTimes.toMutableSet()
                                                updated.remove(customTime)
                                                onSaveSettings(settings.copy(notificationTimes = updated))
                                            }
                                            .padding(horizontal = 10.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            text = formatTimeChipLabel(customTime),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.onPrimary
                                        )
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove custom time",
                                            tint = colors.onPrimary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }

                                val addChipShape = RoundedCornerShape(10.dp)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .clip(addChipShape)
                                        .background(colors.surface)
                                        .border(1.dp, colors.cardBorder, addChipShape)
                                        .clickable {
                                            val cal = Calendar.getInstance()
                                            TimePickerDialog(
                                                context,
                                                { _, hourOfDay, minute ->
                                                    val formatted = String.format(Locale.US, "%02d:%02d", hourOfDay, minute)
                                                    val updated = settings.notificationTimes.toMutableSet()
                                                    updated.add(formatted)
                                                    onSaveSettings(settings.copy(notificationTimes = updated))
                                                },
                                                cal.get(Calendar.HOUR_OF_DAY),
                                                cal.get(Calendar.MINUTE),
                                                false
                                            ).show()
                                        }
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Add custom reminder time",
                                        tint = colors.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Custom Time",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.primary
                                    )
                                }
                            }

                            // Test notification button
                            Button(
                                onClick = {
                                    NotificationScheduler.sendTestNotification(context)
                                    Toast.makeText(context, "Test notification dispatched!", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primary.copy(alpha = 0.08f),
                                    contentColor = colors.primary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                            ) {
                                Text("Send Test Reminder", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }

                            // Background Optimization / Battery Exemption & Exact Alarm Prompt
                            val powerManager = remember(context) {
                                context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                            }
                            var isIgnoringBatteryOptimizations by remember(context, settings.notificationsEnabled) {
                                mutableStateOf(
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                        powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: true
                                    } else {
                                        true
                                    }
                                )
                            }
                            var canScheduleExactAlarms by remember(context, settings.notificationsEnabled) {
                                mutableStateOf(NotificationScheduler.canScheduleExactAlarms(context))
                            }

                            // Re-check whitelist & exact alarm state whenever returning to Settings screen
                            LifecycleResumeEffect(Unit) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                    isIgnoringBatteryOptimizations =
                                        powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: true
                                }
                                canScheduleExactAlarms = NotificationScheduler.canScheduleExactAlarms(context)
                                if (settings.notificationsEnabled) {
                                    NotificationScheduler.scheduleReminders(context, settings.notificationTimes)
                                }
                                onPauseOrDispose { }
                            }

                            if (!canScheduleExactAlarms) {
                                val bannerShape = RoundedCornerShape(14.dp)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(bannerShape)
                                        .background(colors.primary.copy(alpha = 0.06f))
                                        .border(1.dp, colors.primary.copy(alpha = 0.2f), bannerShape)
                                        .padding(14.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.NotificationsActive,
                                                contentDescription = null,
                                                tint = colors.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Allow exact alarms for on-time reminders",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.textMain
                                            )
                                        }
                                        Text(
                                            text = "Android 12+ requires Alarms & Reminders permission so scheduled practice notifications arrive at your exact chosen times.",
                                            fontSize = 11.sp,
                                            color = colors.textSecondary,
                                            lineHeight = 15.sp
                                        )
                                        Button(
                                            onClick = {
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                                    try {
                                                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                                            data = Uri.parse("package:${context.packageName}")
                                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        }
                                                        context.startActivity(intent)
                                                    } catch (_: Exception) {
                                                        try {
                                                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                                data = Uri.parse("package:${context.packageName}")
                                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                            }
                                                            context.startActivity(intent)
                                                        } catch (_: Exception) {
                                                            Toast.makeText(context, "Please enable Alarms & Reminders in system settings", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = colors.primary,
                                                contentColor = colors.onPrimary
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(38.dp)
                                        ) {
                                            Text("Allow Exact Alarms", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            if (!isIgnoringBatteryOptimizations) {
                                val bannerShape = RoundedCornerShape(14.dp)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(bannerShape)
                                        .background(colors.primary.copy(alpha = 0.06f))
                                        .border(1.dp, colors.primary.copy(alpha = 0.2f), bannerShape)
                                        .padding(14.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Bolt,
                                                contentDescription = null,
                                                tint = colors.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Allow background activity for timely reminders",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.textMain
                                            )
                                        }
                                        Text(
                                            text = "Deep sleep mode and OEM battery savers may suppress notifications when the app is idle. Whitelisting ZenMath ensures daily alarms fire promptly.",
                                            fontSize = 11.sp,
                                            color = colors.textSecondary,
                                            lineHeight = 15.sp
                                        )
                                        Button(
                                            onClick = {
                                                var launched = false
                                                try {
                                                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                        data = Uri.parse("package:${context.packageName}")
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    }
                                                    context.startActivity(intent)
                                                    Toast.makeText(context, "Tap Battery > Unrestricted / Allow background activity", Toast.LENGTH_LONG).show()
                                                    launched = true
                                                } catch (_: Exception) {
                                                    try {
                                                        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        }
                                                        context.startActivity(intent)
                                                        launched = true
                                                    } catch (_: Exception) {
                                                        Toast.makeText(context, "Please allow background activity in system settings", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = colors.primary,
                                                contentColor = colors.onPrimary
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(38.dp)
                                        ) {
                                            Text("Allow Background Activity", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Periodic Table Practice Settings
            item {
                SectionHeader(title = "PERIODIC TABLE")
                val pPrefs = periodicProgress.prefs
                val cardShape = RoundedCornerShape(20.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.card)
                        .border(1.dp, colors.cardBorder, cardShape)
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        // MCQ Option count
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("MCQ options", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.textMain)
                                Text("4 (2×2) or 6 (2×3) choices", fontSize = 11.sp, color = colors.textSecondary)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(4, 6).forEach { cnt ->
                                    val on = pPrefs.optionCount == cnt
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (on) colors.primary else colors.surface)
                                            .border(1.dp, if (on) colors.primary else colors.cardBorder, RoundedCornerShape(10.dp))
                                            .clickable { onUpdatePeriodicPrefs { it.copy(optionCount = cnt) } }
                                            .padding(horizontal = 14.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            text = cnt.toString(),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (on) colors.onPrimary else colors.textSecondary
                                        )
                                    }
                                }
                            }
                        }

                        // HSC 41-d rule
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text("HSC block rules (41 d / 27 f)", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.textMain)
                                Text("ON: La, Ac, Th count as d-block", fontSize = 11.sp, color = colors.textSecondary)
                            }
                            ZenToggle(
                                checked = pPrefs.hscBlocks,
                                onCheckedChange = { v -> onUpdatePeriodicPrefs { it.copy(hscBlocks = v) } }
                            )
                        }

                        // Classical groups
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text("Classical groups (IA, IIB…)", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.textMain)
                                Text("Shown alongside IUPAC 1–18", fontSize = 11.sp, color = colors.textSecondary)
                            }
                            ZenToggle(
                                checked = pPrefs.showClassical,
                                onCheckedChange = { v -> onUpdatePeriodicPrefs { it.copy(showClassical = v) } }
                            )
                        }

                        // Detail sheet mass display
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Detail sheet atomic mass", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.textMain)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PeriodicMassDisplay.entries.forEach { md ->
                                    val on = pPrefs.massDisplay == md
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (on) colors.primary else colors.surface)
                                            .border(1.dp, if (on) colors.primary else colors.cardBorder, RoundedCornerShape(10.dp))
                                            .clickable { onUpdatePeriodicPrefs { it.copy(massDisplay = md) } }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = md.label,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (on) colors.onPrimary else colors.textSecondary
                                        )
                                    }
                                }
                            }
                        }

                        // Auto-advance
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text("Auto-advance after answer", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.textMain)
                                Text("Moves to next question after 1.2s", fontSize = 11.sp, color = colors.textSecondary)
                            }
                            ZenToggle(
                                checked = pPrefs.autoAdvance,
                                onCheckedChange = { v -> onUpdatePeriodicPrefs { it.copy(autoAdvance = v) } }
                            )
                        }

                        // Leitner Backup & Reset
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    periodicBackupText = onExportPeriodicJson()
                                    showPeriodicBackupDialog = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, colors.cardBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Leitner JSON", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textMain)
                            }
                            OutlinedButton(
                                onClick = { showPeriodicResetConfirm = true },
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, colors.incorrect.copy(alpha = 0.5f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Reset Leitner", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.incorrect)
                            }
                        }
                    }
                }
            }

            // App About & Attribution Footer
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.app_icon),
                        contentDescription = "ZenMath App Icon",
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "ZenMath",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textMain,
                        letterSpacing = (-0.3).sp
                    )

                    Text(
                        text = "v${com.example.BuildConfig.VERSION_NAME} • Native Android Edition",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textSecondary.copy(alpha = 0.7f),
                        modifier = Modifier.padding(top = 2.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Contribution & Inspiration badge
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.card)
                            .border(1.dp, colors.cardBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = "Contribution",
                            tint = colors.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Inspired by ShihabulSakib/zenmath",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textMain
                        )
                    }

                    Text(
                        text = "Original Creator: Shihabul Sakib",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Normal,
                        color = colors.textSecondary.copy(alpha = 0.5f),
                        modifier = Modifier.padding(top = 5.dp)
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(84.dp))
            }
        }
    }

    if (showPeriodicBackupDialog) {
        AlertDialog(
            onDismissRequest = { showPeriodicBackupDialog = false },
            containerColor = colors.card,
            titleContentColor = colors.textMain,
            textContentColor = colors.textMain,
            title = {
                Text("Periodic Leitner Backup (ptp.v1)", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Copy to back up or paste PeriodicPractice JSON to import Leitner mastery.",
                        fontSize = 12.sp,
                        color = colors.textSecondary
                    )
                    OutlinedTextField(
                        value = periodicBackupText,
                        onValueChange = { periodicBackupText = it },
                        minLines = 4,
                        maxLines = 8,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = colors.textMain
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.primary,
                            unfocusedBorderColor = colors.cardBorder,
                            focusedContainerColor = colors.surface,
                            unfocusedContainerColor = colors.surface
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (val res = onImportPeriodicJson(periodicBackupText)) {
                            is PeriodicImportResult.Success -> {
                                Toast.makeText(context, "Periodic progress imported!", Toast.LENGTH_SHORT).show()
                                showPeriodicBackupDialog = false
                            }
                            is PeriodicImportResult.Failure -> {
                                Toast.makeText(context, "Import failed: ${res.error}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    Text("Import", fontWeight = FontWeight.Bold, color = colors.primary)
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(periodicBackupText))
                            Toast.makeText(context, "Copied Periodic JSON", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text("Copy", fontWeight = FontWeight.Bold, color = colors.primary)
                    }
                    TextButton(onClick = { showPeriodicBackupDialog = false }) {
                        Text("Close", color = colors.textSecondary)
                    }
                }
            }
        )
    }

    if (showPeriodicResetConfirm) {
        AlertDialog(
            onDismissRequest = { showPeriodicResetConfirm = false },
            containerColor = colors.card,
            titleContentColor = colors.textMain,
            textContentColor = colors.textMain,
            title = {
                Text("Reset Periodic Mastery?", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "This clears all 59 element Leitner boxes and Periodic best streak. Your ZenMath session history is untouched.",
                    fontSize = 13.sp,
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetPeriodicProgress()
                        showPeriodicResetConfirm = false
                        Toast.makeText(context, "Periodic mastery reset", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Reset", fontWeight = FontWeight.Bold, color = colors.incorrect)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPeriodicResetConfirm = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    val colors = ZenTheme.colors
    Text(
        text = title,
        fontSize = 10.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 1.5.sp,
        color = colors.textSecondary.copy(alpha = 0.7f),
        modifier = Modifier.padding(bottom = 6.dp)
    )
}
