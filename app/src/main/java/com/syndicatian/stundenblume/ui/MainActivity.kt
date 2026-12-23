package com.syndicatian.stundenblume.ui

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.syndicatian.stundenblume.BuildConfig
import com.syndicatian.stundenblume.data.BlockScheduleMode
import com.syndicatian.stundenblume.data.SettingsRepository
import com.syndicatian.stundenblume.data.StundenblumeSettings
import com.syndicatian.stundenblume.engine.AppIconController
import com.syndicatian.stundenblume.engine.AppIconVariant
import com.syndicatian.stundenblume.engine.TimerPolicy
import com.syndicatian.stundenblume.service.TimesaverAccessibilityService
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.math.roundToLong

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = SettingsRepository.getInstance(applicationContext)
        setContent {
            StundenblumeTheme {
                StundenblumeScreen(repo = repo)
            }
        }
    }
}

@Composable
private fun StundenblumeTheme(content: @Composable () -> Unit) {
    // Palette inspired by the glowing violet & warm-gold Stundenblume icon
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(
            primary = Color(0xFFF6C67A),
            onPrimary = Color(0xFF1A142E),
            secondary = Color(0xFFA78BFA),
            surface = Color(0xFF171630),
            surfaceVariant = Color(0xFF232245),
            background = Color(0xFF0E0D1F)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF5B4BDB),
            onPrimary = Color.White,
            secondary = Color(0xFFD97706),
            surface = Color(0xFFFAF8FF),
            surfaceVariant = Color(0xFFECE8F8),
            background = Color(0xFFF3F0FA)
        )
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
private fun StundenblumeScreen(repo: SettingsRepository) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by repo.settings.collectAsState()
    val serviceRunning by TimesaverAccessibilityService.isRunning.collectAsState()

    var accessibilityEnabled by remember {
        mutableStateOf(SystemStatusHelper.isAccessibilityEnabled(context))
    }
    var batteryUnrestricted by remember {
        mutableStateOf(SystemStatusHelper.isBatteryUnrestricted(context))
    }
    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val secretTrigger = remember { HiddenTriggerDetector(requiredTaps = 7, windowMs = 3_000L) }

    // 1-second ticker while a timed block is running so countdown & Flower↔Cigar icon stay live.
    LaunchedEffect(settings.scheduleMode, settings.blockUntilEpochMs) {
        while (settings.scheduleMode == BlockScheduleMode.TIMED && settings.blockUntilEpochMs != null) {
            nowEpochMs = System.currentTimeMillis()
            if (nowEpochMs >= (settings.blockUntilEpochMs ?: 0L)) {
                break
            }
            delay(1_000L)
        }
        nowEpochMs = System.currentTimeMillis()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityEnabled = SystemStatusHelper.isAccessibilityEnabled(context)
                batteryUnrestricted = SystemStatusHelper.isBatteryUnrestricted(context)
                nowEpochMs = System.currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isServiceActive = serviceRunning || accessibilityEnabled
    val nothingBlocked = TimerPolicy.isNothingBlocked(
        settings = settings,
        isServiceActive = isServiceActive,
        nowEpochMs = nowEpochMs
    )
    var activeIcon by remember { mutableStateOf(AppIconController.currentVariant(context)) }

    // Sync launcher icon (Flower when blocking, Cigar when nothing is blocked).
    LaunchedEffect(nothingBlocked) {
        activeIcon = AppIconController.syncIcon(context, nothingBlocked = nothingBlocked)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            HeaderSection(
                activeIcon = activeIcon,
                onTitleTap = {
                    if (secretTrigger.recordTap()) {
                        val nextUnlocked = !settings.hiddenFeaturesUnlocked
                        repo.setHiddenFeaturesUnlocked(nextUnlocked)
                        Toast.makeText(
                            context,
                            if (nextUnlocked) "Hidden module unlocked" else "Hidden module concealed",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            )

            StatusCard(
                isServiceActive = isServiceActive,
                isServiceConnected = serviceRunning,
                isBatteryUnrestricted = batteryUnrestricted,
                onOpenAccessibility = { SystemStatusHelper.openAccessibilitySettings(context) },
                onPauseNow = {
                    TimesaverAccessibilityService.requestDisableSelf()
                    accessibilityEnabled = false
                },
                onFixBattery = { SystemStatusHelper.openUnrestrictedBatterySettings(context) }
            )

            TimeBlockCard(
                settings = settings,
                nowEpochMs = nowEpochMs,
                onSelectAlways = repo::setAlwaysOnSchedule,
                onStartPreset = { mins ->
                    nowEpochMs = System.currentTimeMillis()
                    repo.startTimedBlock(mins, nowEpochMs)
                },
                onCustomSliderChange = repo::setCustomTimerMinutes,
                onStopTimer = {
                    repo.stopTimedBlock()
                    nowEpochMs = System.currentTimeMillis()
                }
            )

            BlockTargetsCard(
                settings = settings,
                onToggleYoutube = repo::setBlockYoutubeShorts,
                onToggleInstagram = repo::setBlockInstagramReels,
                onToggleBrowsers = repo::setBlockBrowsers
            )

            if (settings.hiddenFeaturesUnlocked) {
                HiddenVaultCard(
                    blockTinder = settings.blockTinder,
                    onToggleTinder = repo::setBlockTinder,
                    onHideVault = { repo.setHiddenFeaturesUnlocked(false) }
                )
            }

            FineTuningCard(
                settings = settings,
                onToggleAllowDm = repo::setAllowDmSingleClips,
                onCooldownChange = repo::setDebounceCooldownMs
            )

            StatsAndTileTipCard(
                totalBlocked = settings.totalBlockedCount,
                onResetCount = repo::resetBlockedCount
            )

            Text(
                text = "v${BuildConfig.VERSION_NAME} • com.syndicatian.stundenblume",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 12.dp)
            )
        }
    }
}

@Composable
private fun HeaderSection(
    activeIcon: AppIconVariant,
    onTitleTap: () -> Unit
) {
    val noRipple = remember { MutableInteractionSource() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Stundenblume",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable(
                interactionSource = noRipple,
                indication = null,
                onClick = onTitleTap
            )
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(
                onClick = {},
                label = { Text("100% Offline") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
            AssistChip(
                onClick = {},
                label = {
                    Text(
                        if (activeIcon == AppIconVariant.FLOWER) {
                            "Icon: Flower (Active)"
                        } else {
                            "Icon: Cigar (Idle)"
                        }
                    )
                }
            )
        }
    }
}

@Composable
private fun StatusCard(
    isServiceActive: Boolean,
    isServiceConnected: Boolean,
    isBatteryUnrestricted: Boolean,
    onOpenAccessibility: () -> Unit,
    onPauseNow: () -> Unit,
    onFixBattery: () -> Unit
) {
    val okColor = Color(0xFF22C55E)
    val warnColor = Color(0xFFF59E0B)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Service & Resilience",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (isServiceActive) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = if (isServiceActive) okColor else warnColor
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isServiceActive) "Blocker Active" else "Blocker Paused / Off",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = if (isServiceActive) {
                            "Scoped strictly to whitelisted packages."
                        } else {
                            "Enable Stundenblume in Android Accessibility Settings."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isServiceActive) {
                    Button(onClick = onOpenAccessibility, modifier = Modifier.weight(1f)) {
                        Text("Enable Service")
                    }
                } else {
                    if (isServiceConnected) {
                        OutlinedButton(onClick = onPauseNow, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Rounded.PauseCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Pause (Banking)")
                        }
                    }
                    OutlinedButton(onClick = onOpenAccessibility, modifier = Modifier.weight(1f)) {
                        Text("Settings")
                    }
                }
            }

            HorizontalDivider()

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.BatteryChargingFull,
                    contentDescription = null,
                    tint = if (isBatteryUnrestricted) okColor else warnColor
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBatteryUnrestricted) "Battery: Unrestricted" else "Battery: Restricted",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = if (isBatteryUnrestricted) {
                            "Protected from Samsung/Xiaomi background killing."
                        } else {
                            "Set to Unrestricted so Android doesn't kill the service."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!isBatteryUnrestricted) {
                    TextButton(onClick = onFixBattery) { Text("Fix") }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimeBlockCard(
    settings: StundenblumeSettings,
    nowEpochMs: Long,
    onSelectAlways: () -> Unit,
    onStartPreset: (Int) -> Unit,
    onCustomSliderChange: (Int) -> Unit,
    onStopTimer: () -> Unit
) {
    val remainingMs = TimerPolicy.remainingMillis(settings, nowEpochMs)
    val isTimedActive = settings.scheduleMode == BlockScheduleMode.TIMED && remainingMs > 0L

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Time-Limited Block",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (isTimedActive) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Blocking ends in",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = TimerPolicy.formatRemaining(remainingMs),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        TextButton(onClick = onStopTimer) {
                            Text("End Now")
                        }
                    }
                }
            } else if (settings.scheduleMode == BlockScheduleMode.TIMED) {
                Text(
                    text = "Timer finished — nothing is currently blocked (Cigar icon active).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val presets = listOf(15 to "15m", 30 to "30m", 60 to "1h", 120 to "2h")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = settings.scheduleMode == BlockScheduleMode.ALWAYS,
                    onClick = onSelectAlways,
                    label = { Text("Always On") }
                )
                presets.forEach { (minutes, label) ->
                    FilterChip(
                        selected = isTimedActive && settings.customTimerMinutes == minutes,
                        onClick = { onStartPreset(minutes) },
                        label = { Text(label) }
                    )
                }
            }

            HorizontalDivider()

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Custom Duration",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = formatMinutesLabel(settings.customTimerMinutes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Slider(
                    value = settings.customTimerMinutes.toFloat(),
                    onValueChange = { raw ->
                        val stepped = ((raw / 5f).roundToInt() * 5).coerceIn(
                            StundenblumeSettings.MIN_TIMER_MINUTES,
                            StundenblumeSettings.MAX_TIMER_MINUTES
                        )
                        onCustomSliderChange(stepped)
                    },
                    valueRange = StundenblumeSettings.MIN_TIMER_MINUTES.toFloat()..StundenblumeSettings.MAX_TIMER_MINUTES.toFloat()
                )
                OutlinedButton(
                    onClick = { onStartPreset(settings.customTimerMinutes) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Start ${formatMinutesLabel(settings.customTimerMinutes)} Block")
                }
            }
        }
    }
}

private fun formatMinutesLabel(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

@Composable
private fun BlockTargetsCard(
    settings: StundenblumeSettings,
    onToggleYoutube: (Boolean) -> Unit,
    onToggleInstagram: (Boolean) -> Unit,
    onToggleBrowsers: (Boolean) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Block Targets",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            ToggleRow(
                title = "YouTube Shorts",
                subtitle = "Native YouTube app player",
                checked = settings.blockYoutubeShorts,
                onCheckedChange = onToggleYoutube
            )
            HorizontalDivider()
            ToggleRow(
                title = "Instagram Reels",
                subtitle = "Native Instagram Reels viewer",
                checked = settings.blockInstagramReels,
                onCheckedChange = onToggleInstagram
            )
            HorizontalDivider()
            ToggleRow(
                title = "Mobile Browsers",
                subtitle = "Chrome, Samsung Internet, Firefox, Brave, Edge, Opera, Vivaldi",
                checked = settings.blockBrowsers,
                onCheckedChange = onToggleBrowsers
            )
        }
    }
}

@Composable
private fun HiddenVaultCard(
    blockTinder: Boolean,
    onToggleTinder: (Boolean) -> Unit,
    onHideVault: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Hidden Module",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                TextButton(onClick = onHideVault) {
                    Text("Hide")
                }
            }

            ToggleRow(
                title = "Disable Tinder",
                subtitle = "Immediately exits com.tinder to Home when opened",
                checked = blockTinder,
                onCheckedChange = onToggleTinder
            )
        }
    }
}

@Composable
private fun FineTuningCard(
    settings: StundenblumeSettings,
    onToggleAllowDm: (Boolean) -> Unit,
    onCooldownChange: (Long) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Behavior & Debounce",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            ToggleRow(
                title = "Allow clips opened from DMs",
                subtitle = "30s grace window for Instagram DMs & single /reel/ links",
                checked = settings.allowDmSingleClips,
                onCheckedChange = onToggleAllowDm
            )

            HorizontalDivider()

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Action Cooldown",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "${settings.debounceCooldownMs} ms",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = "Prevents rapid UI events from firing double-back presses.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Slider(
                    value = settings.debounceCooldownMs.toFloat(),
                    onValueChange = { onCooldownChange((it / 50f).roundToLong() * 50L) },
                    valueRange = StundenblumeSettings.MIN_COOLDOWN_MS.toFloat()..StundenblumeSettings.MAX_COOLDOWN_MS.toFloat(),
                    steps = 9
                )
            }
        }
    }
}

@Composable
private fun StatsAndTileTipCard(
    totalBlocked: Int,
    onResetCount: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Blocks Triggered (Local Only)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = totalBlocked.toString(),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (totalBlocked > 0) {
                    TextButton(onClick = onResetCount) { Text("Reset") }
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = "Banking tip: Add the \"Stundenblume\" tile to your Quick Settings shade " +
                        "for one-tap pause before opening banking apps.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
