package com.syndicatian.stundenblume.ui

import android.app.Activity
import android.content.Context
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.syndicatian.stundenblume.BuildConfig
import com.syndicatian.stundenblume.R
import com.syndicatian.stundenblume.data.BlockScheduleMode
import com.syndicatian.stundenblume.data.SettingsRepository
import com.syndicatian.stundenblume.data.StundenblumeSettings
import com.syndicatian.stundenblume.engine.AppIconController
import com.syndicatian.stundenblume.engine.TimerPolicy
import com.syndicatian.stundenblume.service.TimesaverAccessibilityService
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.math.roundToLong

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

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
    var showHelpSheet by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }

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
    val targetMorphProgress = when {
        nothingBlocked -> 1f
        isTimedActive && remainingMs <= closingThresholdMs -> 0.5f
        else -> 0f
    }

    LaunchedEffect(nothingBlocked) {
        AppIconController.syncIcon(context, nothingBlocked = nothingBlocked)
    }

    StundenblumeTheme(nothingBlocked = nothingBlocked) {
        StundenblumeScreen(
            settings = settings,
            targetMorphProgress = targetMorphProgress,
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
                        context.getString(
                            if (nextUnlocked) R.string.toast_hidden_unlocked else R.string.toast_hidden_concealed
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onOpenHelp = { showHelpSheet = true },
            onOpenLanguage = { showLanguageDialog = true },
            onPrimaryHeroAction = {
                when {
                    !isServiceActive -> SystemStatusHelper.openAccessibilitySettings(context)
                    settings.isSoftPaused -> repo.setSoftPaused(false)
                    nothingBlocked && settings.scheduleMode == BlockScheduleMode.TIMED -> {
                        repo.setAlwaysOnSchedule()
                    }
                    nothingBlocked -> {
                        repo.setBlockYoutubeShorts(true)
                        repo.setBlockInstagramReels(true)
                    }
                    else -> repo.setSoftPaused(true)
                }
            },
            onHardPause = {
                TimesaverAccessibilityService.requestDisableSelf()
                accessibilityEnabled = false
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

        if (showHelpSheet) {
            StundenblumeHelpSheet(onDismiss = { showHelpSheet = false })
        }

        if (showLanguageDialog) {
            LanguagePickerDialog(
                currentTag = settings.languageTag,
                onSelect = { tag ->
                    showLanguageDialog = false
                    if (tag != settings.languageTag) {
                        repo.setLanguageTag(tag)
                        (context as? Activity)?.recreate()
                    }
                },
                onDismiss = { showLanguageDialog = false }
            )
        }
    }
}

@Composable
private fun StundenblumeTheme(
    nothingBlocked: Boolean,
    content: @Composable () -> Unit
) {
    val animSpec = tween<Color>(durationMillis = 550)

    // Protected: Matte Obsidian + Muted Brass
    // Unwatched (Grey Gentlemen): Ink Charcoal + Overcast Slate + Chalk Ash
    val primary by animateColorAsState(
        targetValue = if (nothingBlocked) Color(0xFFC2C9CE) else Color(0xFFC9A96E),
        animationSpec = animSpec,
        label = "primary"
    )
    val secondary by animateColorAsState(
        targetValue = if (nothingBlocked) Color(0xFF7C8791) else Color(0xFFA39A88),
        animationSpec = animSpec,
        label = "secondary"
    )
    val background by animateColorAsState(
        targetValue = if (nothingBlocked) Color(0xFF121416) else Color(0xFF111110),
        animationSpec = animSpec,
        label = "background"
    )
    val surface by animateColorAsState(
        targetValue = if (nothingBlocked) Color(0xFF1B1E22) else Color(0xFF1A1A18),
        animationSpec = animSpec,
        label = "surface"
    )
    val surfaceVariant by animateColorAsState(
        targetValue = if (nothingBlocked) Color(0xFF252A30) else Color(0xFF242420),
        animationSpec = animSpec,
        label = "surfaceVariant"
    )

    val colors = darkColorScheme(
        primary = primary,
        onPrimary = Color(0xFF111315),
        secondary = secondary,
        surface = surface,
        surfaceVariant = surfaceVariant,
        background = background,
        onBackground = Color(0xFFEAECEB),
        onSurface = Color(0xFFEAECEB),
        onSurfaceVariant = Color(0xFF8E959B)
    )
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
private fun StundenblumeScreen(
    settings: StundenblumeSettings,
    targetMorphProgress: Float,
    isServiceActive: Boolean,
    isServiceConnected: Boolean,
    isBatteryUnrestricted: Boolean,
    nothingBlocked: Boolean,
    isTimedActive: Boolean,
    remainingMs: Long,
    onTitleTap: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenLanguage: () -> Unit,
    onPrimaryHeroAction: () -> Unit,
    onHardPause: () -> Unit,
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

    val morphProgress by animateFloatAsState(
        targetValue = targetMorphProgress,
        animationSpec = tween(durationMillis = 550),
        label = "momoMorph"
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            TopBar(
                totalBlocked = settings.totalBlockedCount,
                onTitleTap = onTitleTap,
                onOpenHelp = onOpenHelp
            )

            HeroBannerCard(
                morphProgress = morphProgress,
                settings = settings,
                isServiceActive = isServiceActive,
                nothingBlocked = nothingBlocked,
                isTimedActive = isTimedActive,
                remainingMs = remainingMs,
                onPrimaryAction = onPrimaryHeroAction,
                onStopTimer = onStopTimer
            )

            if (!isBatteryUnrestricted) {
                BatteryWarningBanner(onFixBattery = onFixBattery)
            }

            // Side-by-side Shorts & Reels tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TargetSquareTile(
                    title = stringResource(R.string.target_shorts),
                    checked = settings.blockYoutubeShorts,
                    onCheckedChange = onToggleYoutube,
                    modifier = Modifier.weight(1f),
                    glyph = { tint ->
                        ShortsGlyph(tint = tint, modifier = Modifier.size(30.dp))
                    }
                )
                TargetSquareTile(
                    title = stringResource(R.string.target_reels),
                    checked = settings.blockInstagramReels,
                    onCheckedChange = onToggleInstagram,
                    modifier = Modifier.weight(1f),
                    glyph = { tint ->
                        ReelsGlyph(tint = tint, modifier = Modifier.size(30.dp))
                    }
                )
            }

            if (settings.hiddenFeaturesUnlocked) {
                HiddenTinderCard(
                    checked = settings.blockTinder,
                    onCheckedChange = onToggleTinder,
                    onHide = onHideVault
                )
            }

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

            AdvancedSettingsSection(
                expanded = advancedExpanded,
                onToggleExpand = { advancedExpanded = !advancedExpanded },
                settings = settings,
                isServiceConnected = isServiceConnected,
                isBatteryUnrestricted = isBatteryUnrestricted,
                onToggleBrowsers = onToggleBrowsers,
                onToggleAllowDm = onToggleAllowDm,
                onCooldownChange = onCooldownChange,
                onOpenLanguage = onOpenLanguage,
                onHardPause = onHardPause,
                onOpenAccessibility = onOpenAccessibility,
                onFixBattery = onFixBattery,
                onResetCount = onResetCount
            )

            Text(
                text = stringResource(R.string.footer_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 2.dp, bottom = 10.dp)
            )
        }
    }
}

@Composable
private fun TopBar(
    totalBlocked: Int,
    onTitleTap: () -> Unit,
    onOpenHelp: () -> Unit
) {
    val noRipple = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.clickable(
                interactionSource = noRipple,
                indication = null,
                onClick = onTitleTap
            )
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = totalBlocked.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onOpenHelp,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.HelpOutline,
                    contentDescription = stringResource(R.string.help_title),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun HeroBannerCard(
    morphProgress: Float,
    settings: StundenblumeSettings,
    isServiceActive: Boolean,
    nothingBlocked: Boolean,
    isTimedActive: Boolean,
    remainingMs: Long,
    onPrimaryAction: () -> Unit,
    onStopTimer: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary

    val titleRes = when {
        !isServiceActive -> R.string.status_service_off
        nothingBlocked -> R.string.status_soft_paused
        morphProgress >= 0.4f -> R.string.status_closing
        else -> R.string.status_protected
    }

    val subtitleText = when {
        !isServiceActive -> stringResource(R.string.subtitle_service_off)
        settings.isSoftPaused -> stringResource(R.string.subtitle_soft_paused)
        !TimerPolicy.hasAnyTargetEnabled(settings) -> stringResource(R.string.subtitle_no_targets)
        nothingBlocked && settings.scheduleMode == BlockScheduleMode.TIMED -> {
            stringResource(R.string.subtitle_timer_ended)
        }
        isTimedActive -> TimerPolicy.formatRemaining(remainingMs)
        else -> stringResource(R.string.subtitle_protected)
    }

    val buttonLabelRes = when {
        !isServiceActive -> R.string.action_enable_service
        nothingBlocked -> R.string.action_resume
        else -> R.string.action_pause
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            MomoHeroEmblem(
                progress = morphProgress,
                accent = accent,
                modifier = Modifier.size(100.dp)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = accent
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isTimedActive && !nothingBlocked) {
                        Text(
                            text = stringResource(R.string.action_end_timer),
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable(onClick = onStopTimer)
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))

                Button(
                    onClick = onPrimaryAction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = if (!isServiceActive || nothingBlocked) {
                            Icons.Rounded.PlayArrow
                        } else {
                            Icons.Rounded.Pause
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(buttonLabelRes),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun BatteryWarningBanner(onFixBattery: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFD97706).copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color(0xFFD97706).copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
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
                    tint = Color(0xFFD97706),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.battery_restricted_banner),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
            }
            TextButton(onClick = onFixBattery) {
                Text(
                    text = stringResource(R.string.action_fix),
                    color = Color(0xFFD97706),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun TargetSquareTile(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    glyph: @Composable (Color) -> Unit
) {
    val tint = if (checked) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.clickable { onCheckedChange(!checked) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            glyph(tint)
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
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
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.target_tinder),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onHide) {
                Text(stringResource(R.string.action_hide), style = MaterialTheme.typography.labelMedium)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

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
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
        selectedLabelColor = MaterialTheme.colorScheme.primary
    )
    val chipShape = RoundedCornerShape(10.dp)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Row 1: Always | 15m | 30m
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = settings.scheduleMode == BlockScheduleMode.ALWAYS && !settings.isSoftPaused,
                onClick = onSelectAlways,
                shape = chipShape,
                colors = chipColors,
                modifier = Modifier.weight(1f),
                label = {
                    Text(
                        text = stringResource(R.string.timer_always),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            )
            FilterChip(
                selected = isTimedActive && settings.customTimerMinutes == 15,
                onClick = { onStartPreset(15) },
                shape = chipShape,
                colors = chipColors,
                modifier = Modifier.weight(1f),
                label = {
                    Text("15m", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            )
            FilterChip(
                selected = isTimedActive && settings.customTimerMinutes == 30,
                onClick = { onStartPreset(30) },
                shape = chipShape,
                colors = chipColors,
                modifier = Modifier.weight(1f),
                label = {
                    Text("30m", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            )
        }

        // Row 2: 1h | 2h | Custom
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = isTimedActive && settings.customTimerMinutes == 60,
                onClick = { onStartPreset(60) },
                shape = chipShape,
                colors = chipColors,
                modifier = Modifier.weight(1f),
                label = {
                    Text("1h", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            )
            FilterChip(
                selected = isTimedActive && settings.customTimerMinutes == 120,
                onClick = { onStartPreset(120) },
                shape = chipShape,
                colors = chipColors,
                modifier = Modifier.weight(1f),
                label = {
                    Text("2h", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            )
            FilterChip(
                selected = customExpanded,
                onClick = onToggleCustom,
                shape = chipShape,
                colors = chipColors,
                modifier = Modifier.weight(1f),
                label = {
                    Text(
                        text = stringResource(R.string.timer_custom),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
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
                        Text(
                            text = stringResource(R.string.timer_duration),
                            style = MaterialTheme.typography.bodyMedium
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
                    Button(
                        onClick = { onStartPreset(settings.customTimerMinutes) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            stringResource(
                                R.string.timer_start_format,
                                formatMinutesLabel(settings.customTimerMinutes)
                            )
                        )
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
    isServiceConnected: Boolean,
    isBatteryUnrestricted: Boolean,
    onToggleBrowsers: (Boolean) -> Unit,
    onToggleAllowDm: (Boolean) -> Unit,
    onCooldownChange: (Long) -> Unit,
    onOpenLanguage: () -> Unit,
    onHardPause: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onFixBattery: () -> Unit,
    onResetCount: () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "chevron"
    )
    val buttonShape = RoundedCornerShape(10.dp)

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
                    text = stringResource(R.string.advanced_settings_title),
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

                    // Mobile Browsers
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.adv_browsers_title),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = stringResource(R.string.adv_browsers_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = settings.blockBrowsers,
                            onCheckedChange = onToggleBrowsers
                        )
                    }

                    HorizontalDivider()

                    // Allow DM single clips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.adv_dm_title),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = stringResource(R.string.adv_dm_subtitle),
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

                    // Action Cooldown
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.adv_cooldown_title),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = stringResource(R.string.adv_cooldown_ms, settings.debounceCooldownMs),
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

                    // Language picker
                    val currentLanguageLabel = when (settings.languageTag) {
                        "en" -> "English"
                        "ko" -> "한국어"
                        "de" -> "Deutsch"
                        else -> stringResource(R.string.adv_language_system)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenLanguage)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.adv_language_title),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = currentLanguageLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider()

                    if (isServiceConnected) {
                        OutlinedButton(
                            onClick = onHardPause,
                            shape = buttonShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.adv_hard_pause))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenAccessibility,
                            shape = buttonShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.adv_accessibility))
                        }
                        OutlinedButton(
                            onClick = onFixBattery,
                            shape = buttonShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                stringResource(
                                    if (isBatteryUnrestricted) R.string.adv_battery_ok else R.string.adv_battery_fix
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.adv_blocks_triggered, settings.totalBlockedCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (settings.totalBlockedCount > 0) {
                            TextButton(onClick = onResetCount) {
                                Text(stringResource(R.string.action_reset))
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.adv_banking_tip),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

@Composable
private fun LanguagePickerDialog(
    currentTag: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(
        "" to stringResource(R.string.adv_language_system),
        "en" to "English",
        "ko" to "한국어",
        "de" to "Deutsch"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.adv_language_title)) },
        text = {
            Column {
                options.forEach { (tag, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(tag) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = currentTag == tag,
                            onClick = { onSelect(tag) }
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(text = label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.help_close))
            }
        }
    )
}
