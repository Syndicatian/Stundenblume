package com.syndicatian.stundenblume.ui

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.syndicatian.stundenblume.BuildConfig
import com.syndicatian.stundenblume.data.BlockScheduleMode
import com.syndicatian.stundenblume.data.SettingsRepository
import com.syndicatian.stundenblume.data.StundenblumeSettings
import com.syndicatian.stundenblume.engine.AppIconController
import com.syndicatian.stundenblume.engine.TimerPolicy
import com.syndicatian.stundenblume.service.TimesaverAccessibilityService
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private enum class EmblemState {
    BLOOMING,
    CLOSING,
    CIGAR
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = SettingsRepository.getInstance(applicationContext)
        setContent {
            StundenblumeApp(repo = repo)
        }
    }
}

@Composable
private fun StundenblumeApp(repo: SettingsRepository) {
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

    LaunchedEffect(settings.scheduleMode, settings.blockUntilEpochMs) {
        while (settings.scheduleMode == BlockScheduleMode.TIMED && settings.blockUntilEpochMs != null) {
            nowEpochMs = System.currentTimeMillis()
            if (nowEpochMs >= (settings.blockUntilEpochMs ?: 0L)) break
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
    val remainingMs = TimerPolicy.remainingMillis(settings, nowEpochMs)
    val isTimedActive = settings.scheduleMode == BlockScheduleMode.TIMED && remainingMs > 0L

    val closingThresholdMs = (settings.customTimerMinutes * 60_000L * 0.15f)
        .toLong()
        .coerceAtLeast(60_000L)
    val emblemState = when {
        nothingBlocked -> EmblemState.CIGAR
        isTimedActive && remainingMs <= closingThresholdMs -> EmblemState.CLOSING
        else -> EmblemState.BLOOMING
    }

    LaunchedEffect(nothingBlocked) {
        AppIconController.syncIcon(context, nothingBlocked = nothingBlocked)
    }

    StundenblumeTheme(nothingBlocked = nothingBlocked) {
        StundenblumeScreen(
            settings = settings,
            emblemState = emblemState,
            isServiceActive = isServiceActive,
            isServiceConnected = serviceRunning,
            isBatteryUnrestricted = batteryUnrestricted,
            nothingBlocked = nothingBlocked,
            isTimedActive = isTimedActive,
            remainingMs = remainingMs,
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
            },
            onOrbClick = {
                when {
                    !isServiceActive -> SystemStatusHelper.openAccessibilitySettings(context)
                    nothingBlocked && settings.scheduleMode == BlockScheduleMode.TIMED -> {
                        repo.setAlwaysOnSchedule()
                    }
                    serviceRunning -> {
                        TimesaverAccessibilityService.requestDisableSelf()
                        accessibilityEnabled = false
                    }
                    else -> SystemStatusHelper.openAccessibilitySettings(context)
                }
            },
            onOpenAccessibility = { SystemStatusHelper.openAccessibilitySettings(context) },
            onFixBattery = { SystemStatusHelper.openUnrestrictedBatterySettings(context) },
            onSelectAlways = repo::setAlwaysOnSchedule,
            onStartPreset = { mins ->
                nowEpochMs = System.currentTimeMillis()
                repo.startTimedBlock(mins, nowEpochMs)
            },
            onCustomSliderChange = repo::setCustomTimerMinutes,
            onStopTimer = {
                repo.stopTimedBlock()
                nowEpochMs = System.currentTimeMillis()
            },
            onToggleYoutube = repo::setBlockYoutubeShorts,
            onToggleInstagram = repo::setBlockInstagramReels,
            onToggleBrowsers = repo::setBlockBrowsers,
            onToggleTinder = repo::setBlockTinder,
            onHideVault = { repo.setHiddenFeaturesUnlocked(false) },
            onToggleAllowDm = repo::setAllowDmSingleClips,
            onCooldownChange = repo::setDebounceCooldownMs,
            onResetCount = repo::resetBlockedCount
        )
    }
}

@Composable
private fun StundenblumeTheme(
    nothingBlocked: Boolean,
    content: @Composable () -> Unit
) {
    val animSpec = tween<Color>(durationMillis = 550)

    val primary by animateColorAsState(
        targetValue = if (nothingBlocked) Color(0xFF38BDF8) else Color(0xFFF6C67A),
        animationSpec = animSpec,
        label = "primary"
    )
    val secondary by animateColorAsState(
        targetValue = if (nothingBlocked) Color(0xFF94A3B8) else Color(0xFFA78BFA),
        animationSpec = animSpec,
        label = "secondary"
    )
    val background by animateColorAsState(
        targetValue = if (nothingBlocked) Color(0xFF141517) else Color(0xFF0E0D1F),
        animationSpec = animSpec,
        label = "background"
    )
    val surface by animateColorAsState(
        targetValue = if (nothingBlocked) Color(0xFF1E2024) else Color(0xFF171630),
        animationSpec = animSpec,
        label = "surface"
    )
    val surfaceVariant by animateColorAsState(
        targetValue = if (nothingBlocked) Color(0xFF282B30) else Color(0xFF232245),
        animationSpec = animSpec,
        label = "surfaceVariant"
    )

    val colors = darkColorScheme(
        primary = primary,
        onPrimary = Color(0xFF121218),
        secondary = secondary,
        surface = surface,
        surfaceVariant = surfaceVariant,
        background = background,
        onBackground = Color(0xFFF3F4F6),
        onSurface = Color(0xFFF3F4F6),
        onSurfaceVariant = Color(0xFF9CA3AF)
    )
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
private fun StundenblumeScreen(
    settings: StundenblumeSettings,
    emblemState: EmblemState,
    isServiceActive: Boolean,
    isServiceConnected: Boolean,
    isBatteryUnrestricted: Boolean,
    nothingBlocked: Boolean,
    isTimedActive: Boolean,
    remainingMs: Long,
    onTitleTap: () -> Unit,
    onOrbClick: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onFixBattery: () -> Unit,
    onSelectAlways: () -> Unit,
    onStartPreset: (Int) -> Unit,
    onCustomSliderChange: (Int) -> Unit,
    onStopTimer: () -> Unit,
    onToggleYoutube: (Boolean) -> Unit,
    onToggleInstagram: (Boolean) -> Unit,
    onToggleBrowsers: (Boolean) -> Unit,
    onToggleTinder: (Boolean) -> Unit,
    onHideVault: () -> Unit,
    onToggleAllowDm: (Boolean) -> Unit,
    onCooldownChange: (Long) -> Unit,
    onResetCount: () -> Unit
) {
    var advancedExpanded by remember { mutableStateOf(false) }
    var customTimerExpanded by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar: Title (7-tap secret trigger) + subtle blocked counter pill
            TopBar(
                totalBlocked = settings.totalBlockedCount,
                onTitleTap = onTitleTap
            )

            // Central Momo Hero Orb
            HeroOrbSection(
                emblemState = emblemState,
                isServiceActive = isServiceActive,
                isServiceConnected = isServiceConnected,
                nothingBlocked = nothingBlocked,
                isTimedActive = isTimedActive,
                remainingMs = remainingMs,
                onOrbClick = onOrbClick,
                onStopTimer = onStopTimer
            )

            // Conditional Battery Warning (only shown when restricted)
            if (!isBatteryUnrestricted) {
                BatteryWarningBanner(onFixBattery = onFixBattery)
            }

            // Big, clean NoShorts-style target toggle cards
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TargetToggleCard(
                    icon = Icons.Rounded.PlayArrow,
                    title = "Shorts",
                    checked = settings.blockYoutubeShorts,
                    onCheckedChange = onToggleYoutube
                )
                TargetToggleCard(
                    icon = Icons.Rounded.Movie,
                    title = "Reels",
                    checked = settings.blockInstagramReels,
                    onCheckedChange = onToggleInstagram
                )
                TargetToggleCard(
                    icon = Icons.Rounded.Language,
                    title = "Browsers",
                    checked = settings.blockBrowsers,
                    onCheckedChange = onToggleBrowsers
                )

                if (settings.hiddenFeaturesUnlocked) {
                    HiddenTinderCard(
                        checked = settings.blockTinder,
                        onCheckedChange = onToggleTinder,
                        onHide = onHideVault
                    )
                }
            }

            // Compact Timer Strip
            CompactTimerSection(
                settings = settings,
                isTimedActive = isTimedActive,
                customExpanded = customTimerExpanded,
                onToggleCustom = { customTimerExpanded = !customTimerExpanded },
                onSelectAlways = {
                    customTimerExpanded = false
                    onSelectAlways()
                },
                onStartPreset = { mins ->
                    customTimerExpanded = false
                    onStartPreset(mins)
                },
                onCustomSliderChange = onCustomSliderChange
            )

            // Collapsible Advanced Settings
            AdvancedSettingsSection(
                expanded = advancedExpanded,
                onToggleExpand = { advancedExpanded = !advancedExpanded },
                settings = settings,
                isBatteryUnrestricted = isBatteryUnrestricted,
                onToggleAllowDm = onToggleAllowDm,
                onCooldownChange = onCooldownChange,
                onOpenAccessibility = onOpenAccessibility,
                onFixBattery = onFixBattery,
                onResetCount = onResetCount
            )

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun TopBar(
    totalBlocked: Int,
    onTitleTap: () -> Unit
) {
    val noRipple = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Stundenblume",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.clickable(
                interactionSource = noRipple,
                indication = null,
                onClick = onTitleTap
            )
        )
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = totalBlocked.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun HeroOrbSection(
    emblemState: EmblemState,
    isServiceActive: Boolean,
    isServiceConnected: Boolean,
    nothingBlocked: Boolean,
    isTimedActive: Boolean,
    remainingMs: Long,
    onOrbClick: () -> Unit,
    onStopTimer: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surface

    val statusText = when {
        !isServiceActive -> "PAUSED"
        nothingBlocked -> "UNWATCHED"
        emblemState == EmblemState.CLOSING -> "CLOSING"
        else -> "PROTECTED"
    }

    val actionHint = when {
        !isServiceActive -> "Tap to enable"
        nothingBlocked -> "Tap to protect"
        isServiceConnected -> "Tap to pause (Banking)"
        else -> "Tap for settings"
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(vertical = 4.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = surface,
            border = BorderStroke(2.5.dp, accent.copy(alpha = 0.75f)),
            shadowElevation = 10.dp,
            modifier = Modifier
                .size(176.dp)
                .clip(CircleShape)
                .clickable(onClick = onOrbClick)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.16f),
                                Color.Transparent
                            )
                        )
                    )
            ) {
                MomoEmblemCanvas(
                    state = emblemState,
                    accent = accent,
                    modifier = Modifier.size(116.dp)
                )
            }
        }

        Text(
            text = statusText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
            color = accent
        )

        if (isTimedActive) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = TimerPolicy.formatRemaining(remainingMs),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "·",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "End",
                    style = MaterialTheme.typography.bodyMedium,
                    color = accent,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable(onClick = onStopTimer)
                )
            }
        } else {
            Text(
                text = actionHint,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MomoEmblemCanvas(
    state: EmblemState,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f

        // Subtle clock-ring dial shared across all 3 states
        val ringRadius = w * 0.44f
        drawCircle(
            color = accent.copy(alpha = 0.16f),
            radius = ringRadius,
            center = Offset(cx, cy),
            style = Stroke(width = 1.5.dp.toPx())
        )

        when (state) {
            EmblemState.BLOOMING -> {
                val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                // Stem
                drawLine(
                    color = accent.copy(alpha = 0.8f),
                    start = Offset(cx, cy + h * 0.14f),
                    end = Offset(cx, h * 0.88f),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // Center petal
                val centerPetal = Path().apply {
                    moveTo(cx, cy + h * 0.14f)
                    quadraticTo(cx - w * 0.14f, cy - h * 0.08f, cx, h * 0.14f)
                    quadraticTo(cx + w * 0.14f, cy - h * 0.08f, cx, cy + h * 0.14f)
                }
                drawPath(centerPetal, color = accent.copy(alpha = 0.25f))
                drawPath(centerPetal, color = accent, style = stroke)

                // Left outer petal
                val leftPetal = Path().apply {
                    moveTo(cx, cy + h * 0.14f)
                    quadraticTo(cx - w * 0.28f, cy + h * 0.04f, cx - w * 0.34f, cy - h * 0.14f)
                    quadraticTo(cx - w * 0.14f, cy - h * 0.10f, cx, cy + h * 0.14f)
                }
                drawPath(leftPetal, color = accent.copy(alpha = 0.18f))
                drawPath(leftPetal, color = accent, style = stroke)

                // Right outer petal
                val rightPetal = Path().apply {
                    moveTo(cx, cy + h * 0.14f)
                    quadraticTo(cx + w * 0.28f, cy + h * 0.04f, cx + w * 0.34f, cy - h * 0.14f)
                    quadraticTo(cx + w * 0.14f, cy - h * 0.10f, cx, cy + h * 0.14f)
                }
                drawPath(rightPetal, color = accent.copy(alpha = 0.18f))
                drawPath(rightPetal, color = accent, style = stroke)

                // Gold core anchor
                drawCircle(
                    color = accent,
                    radius = w * 0.055f,
                    center = Offset(cx, cy + h * 0.08f)
                )
            }

            EmblemState.CLOSING -> {
                val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                // Stem
                drawLine(
                    color = accent.copy(alpha = 0.7f),
                    start = Offset(cx, cy + h * 0.18f),
                    end = Offset(cx, h * 0.88f),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // Tightly folded bud
                val bud = Path().apply {
                    moveTo(cx, cy + h * 0.18f)
                    quadraticTo(cx - w * 0.22f, cy, cx - w * 0.10f, h * 0.20f)
                    lineTo(cx, h * 0.16f)
                    lineTo(cx + w * 0.10f, h * 0.20f)
                    quadraticTo(cx + w * 0.22f, cy, cx, cy + h * 0.18f)
                }
                drawPath(bud, color = accent.copy(alpha = 0.22f))
                drawPath(bud, color = accent, style = stroke)

                // Center fold line
                drawLine(
                    color = accent.copy(alpha = 0.7f),
                    start = Offset(cx, h * 0.18f),
                    end = Offset(cx, cy + h * 0.16f),
                    strokeWidth = 1.6.dp.toPx()
                )
            }

            EmblemState.CIGAR -> {
                val cigarW = w * 0.22f
                val cigarH = h * 0.56f
                val left = cx - cigarW / 2f
                val top = cy - cigarH * 0.36f
                val ashColor = Color(0xFF9CA3AF)
                val bodyColor = Color(0xFF4B5563)

                // Subtle cold-blue smoke wisp
                val smoke = Path().apply {
                    moveTo(cx, top - h * 0.04f)
                    quadraticTo(cx - w * 0.08f, top - h * 0.12f, cx + w * 0.04f, top - h * 0.19f)
                }
                drawPath(
                    smoke,
                    color = accent.copy(alpha = 0.7f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )

                // Rolled cigar body
                drawRoundRect(
                    color = bodyColor,
                    topLeft = Offset(left, top),
                    size = Size(cigarW, cigarH),
                    cornerRadius = CornerRadius(cigarW * 0.45f, cigarW * 0.45f)
                )
                drawRoundRect(
                    color = ashColor.copy(alpha = 0.6f),
                    topLeft = Offset(left, top),
                    size = Size(cigarW, cigarH),
                    cornerRadius = CornerRadius(cigarW * 0.45f, cigarW * 0.45f),
                    style = Stroke(width = 1.6.dp.toPx())
                )

                // Diagonal petal-wrap seams
                for (i in 1..3) {
                    val y = top + cigarH * (0.25f + i * 0.17f)
                    drawLine(
                        color = Color(0xFF1F2937),
                        start = Offset(left + 2f, y + 6f),
                        end = Offset(left + cigarW - 2f, y - 6f),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }

                // Cold-blue ember tip
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(left + 2f, top),
                    size = Size(cigarW - 4f, h * 0.065f),
                    cornerRadius = CornerRadius(cigarW * 0.4f, cigarW * 0.4f)
                )
            }
        }
    }
}

@Composable
private fun BatteryWarningBanner(onFixBattery: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF59E0B).copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.BatteryAlert,
                    contentDescription = null,
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Battery restricted",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
            }
            TextButton(onClick = onFixBattery) {
                Text("Fix", color = Color(0xFFF59E0B), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun TargetToggleCard(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (checked) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

@Composable
private fun HiddenTinderCard(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onHide: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(14.dp))
            Text(
                text = "Tinder",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onHide) {
                Text("Hide", style = MaterialTheme.typography.labelMedium)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompactTimerSection(
    settings: StundenblumeSettings,
    isTimedActive: Boolean,
    customExpanded: Boolean,
    onToggleCustom: () -> Unit,
    onSelectAlways: () -> Unit,
    onStartPreset: (Int) -> Unit,
    onCustomSliderChange: (Int) -> Unit
) {
    val presets = listOf(15 to "15m", 30 to "30m", 60 to "1h", 120 to "2h")

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = settings.scheduleMode == BlockScheduleMode.ALWAYS,
                onClick = onSelectAlways,
                label = { Text("Always") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                    selectedLabelColor = MaterialTheme.colorScheme.primary
                )
            )
            presets.forEach { (minutes, label) ->
                FilterChip(
                    selected = isTimedActive && settings.customTimerMinutes == minutes,
                    onClick = { onStartPreset(minutes) },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                        selectedLabelColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
            FilterChip(
                selected = customExpanded,
                onClick = onToggleCustom,
                label = { Text("Custom") }
            )
        }

        AnimatedVisibility(
            visible = customExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Duration", style = MaterialTheme.typography.bodyMedium)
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
                    Button(
                        onClick = { onStartPreset(settings.customTimerMinutes) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Start ${formatMinutesLabel(settings.customTimerMinutes)}")
                    }
                }
            }
        }
    }
}

@Composable
private fun AdvancedSettingsSection(
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    settings: StundenblumeSettings,
    isBatteryUnrestricted: Boolean,
    onToggleAllowDm: (Boolean) -> Unit,
    onCooldownChange: (Long) -> Unit,
    onOpenAccessibility: () -> Unit,
    onFixBattery: () -> Unit,
    onResetCount: () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "chevron"
    )

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Advanced Settings",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.rotate(chevronRotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Allow DM clips",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "30s grace for Instagram DMs & single /reel/ links",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = settings.allowDmSingleClips,
                            onCheckedChange = onToggleAllowDm
                        )
                    }

                    HorizontalDivider()

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Action Cooldown",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${settings.debounceCooldownMs} ms",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Slider(
                            value = settings.debounceCooldownMs.toFloat(),
                            onValueChange = { onCooldownChange((it / 50f).roundToLong() * 50L) },
                            valueRange = StundenblumeSettings.MIN_COOLDOWN_MS.toFloat()..StundenblumeSettings.MAX_COOLDOWN_MS.toFloat(),
                            steps = 9
                        )
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenAccessibility,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Accessibility")
                        }
                        OutlinedButton(
                            onClick = onFixBattery,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isBatteryUnrestricted) "Battery OK" else "Fix Battery")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Blocks triggered: ${settings.totalBlockedCount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (settings.totalBlockedCount > 0) {
                            TextButton(onClick = onResetCount) {
                                Text("Reset")
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "Banking tip: Add the \"Stundenblume\" tile to Quick Settings for one-tap pause.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Text(
                        text = "v${BuildConfig.VERSION_NAME} · 100% Offline · com.syndicatian.stundenblume",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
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
