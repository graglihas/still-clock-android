package app.stillclock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.database.ContentObserver
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateFormat
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.io.IOException
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val DESK_SESSION_MS = 30 * 60 * 1_000L
private const val INHERIT_BRIGHTNESS = -1f

class MainActivity : ComponentActivity() {
    private lateinit var clockSettings: ClockSettings
    private lateinit var powerManager: PowerManager
    private var started by mutableStateOf(false)
    private var resumed by mutableStateOf(false)
    private var screenInteractive by mutableStateOf(false)
    private var pluggedIn by mutableStateOf(false)
    private var inPowerSaver by mutableStateOf(false)
    private var systemMotionAllowed by mutableStateOf(true)
    private var clockRevision by mutableIntStateOf(0)

    private val deviceEvents = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    pluggedIn = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
                }
                Intent.ACTION_SCREEN_OFF -> screenInteractive = false
                Intent.ACTION_SCREEN_ON -> screenInteractive = powerManager.isInteractive
                PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> inPowerSaver = powerManager.isPowerSaveMode
                else -> clockRevision++
            }
        }
    }
    private val animatorScaleUri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
    private val timeFormatUri = Settings.System.getUriFor(Settings.System.TIME_12_24)

    private val systemSettings = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            if (uri == null || uri == animatorScaleUri) systemMotionAllowed = readSystemMotion()
            if (uri == null || uri == timeFormatUri) clockRevision++
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        clockSettings = ClockSettings(this)
        powerManager = getSystemService(PowerManager::class.java)
        setContent { StillClockApp() }
    }

    override fun onStart() {
        super.onStart()
        screenInteractive = powerManager.isInteractive
        inPowerSaver = powerManager.isPowerSaveMode
        systemMotionAllowed = readSystemMotion()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_LOCALE_CHANGED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        val battery = ContextCompat.registerReceiver(this, deviceEvents, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        pluggedIn = battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)?.let { it != 0 } ?: false
        contentResolver.registerContentObserver(
            animatorScaleUri, false, systemSettings,
        )
        contentResolver.registerContentObserver(
            timeFormatUri, false, systemSettings,
        )
        clockRevision++
        started = true
    }

    override fun onResume() {
        super.onResume()
        resumed = true
    }

    override fun onPause() {
        resumed = false
        super.onPause()
    }

    override fun onStop() {
        started = false
        unregisterReceiver(deviceEvents)
        contentResolver.unregisterContentObserver(systemSettings)
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setWindowBrightness(INHERIT_BRIGHTNESS)
        super.onStop()
    }

    @Composable
    private fun StillClockApp() {
        val savedPreferences by clockSettings.preferences.collectAsState(initial = null)
        val preferences = savedPreferences ?: ClockPreferences()
        val musicSource = preferences.musicSource
        var musicVolumePreview by remember(musicSource) { mutableStateOf<MusicVolumePreview?>(null) }
        val musicVolume = musicVolumePreview?.value ?: preferences.musicVolume
        LaunchedEffect(musicVolumePreview, preferences.musicVolume) {
            val preview = musicVolumePreview
            if (preview?.saved == true && preview.value == preferences.musicVolume) {
                musicVolumePreview = null
            }
        }
        val physicalRotation = savedPreferences?.physicalRotation
        LaunchedEffect(physicalRotation) {
            if (physicalRotation == null) return@LaunchedEffect
            val orientation = if (physicalRotation) ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                else ActivityInfo.SCREEN_ORIENTATION_FULL_USER
            if (requestedOrientation != orientation) requestedOrientation = orientation
        }
        val coroutineScope = rememberCoroutineScope()
        var settingsOpen by rememberSaveable { mutableStateOf(false) }
        val overlayVisibility = remember { MutableTransitionState(settingsOpen) }
        overlayVisibility.targetState = settingsOpen
        val overlayActive = overlayVisibility.currentState || !overlayVisibility.isIdle
        var sessionEnd by rememberSaveable { mutableLongStateOf(0L) }
        val now = SystemClock.elapsedRealtime()
        val inSession = sessionEnd > now && sessionEnd - now <= DESK_SESSION_MS
        LaunchedEffect(sessionEnd) {
            if (inSession) delay(sessionEnd - now)
            if (sessionEnd != 0L) sessionEnd = 0L
        }

        val visible = started && screenInteractive
        val bedside = preferences.bedside
        val dark = when (preferences.theme) {
            ThemeChoice.System -> isSystemInDarkTheme()
            ThemeChoice.Dark -> true
            else -> false
        }
        val uiPalette = paletteFor(preferences.theme, dark, false)
        val clockPalette = paletteFor(preferences.theme, dark, bedside)
        val canAnimate = systemMotionAllowed && !inPowerSaver && !preferences.reduceMotion && !bedside
        val sceneMode = if (preferences.motion == Motion.Animated && !canAnimate) Motion.Still else preferences.motion
        val keepAwake = visible &&
            (inSession || (preferences.awake == AwakePolicy.Charging && pluggedIn))
        WindowBehavior(
            lightBars = !uiPalette.dark,
            keepAwake = keepAwake,
            dim = visible && !settingsOpen && bedside,
        )

        val configuration = LocalConfiguration.current
        val locale = configuration.locales[0]
        val stacked = configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        val revision = clockRevision
        val twentyFourHour = when (preferences.timeFormat) {
            TimeFormat.System -> remember(revision, locale) { DateFormat.is24HourFormat(this) }
            TimeFormat.Twelve -> false
            TimeFormat.TwentyFour -> true
        }
        val showSeconds = preferences.seconds && !bedside
        val formatter = remember(revision, locale, twentyFourHour, showSeconds, preferences.dateStyle) {
            ClockFormatter(ZoneId.systemDefault(), locale, twentyFourHour, showSeconds, preferences.dateStyle)
        }
        val timeState = remember(formatter, visible) {
            mutableStateOf(DisplayedTime(formatter.readingAt(System.currentTimeMillis()), false))
        }
        LaunchedEffect(formatter, visible) {
            if (!visible) return@LaunchedEffect
            while (isActive) {
                val wallTime = System.currentTimeMillis()
                val reading = formatter.readingAt(wallTime)
                val previous = timeState.value.reading
                if (reading != previous) {
                    timeState.value = DisplayedTime(reading, reading.interval == previous.interval + 1)
                }
                delay(formatter.delayToNextTick(wallTime))
            }
        }

        BackHandler(enabled = settingsOpen) { settingsOpen = false }
        ClockMusic(preferences, musicVolume, visible && resumed)
        MaterialTheme(colorScheme = uiPalette.scheme()) {
            val current = timeState.value
            Box(Modifier.fillMaxSize()) {
                Box(if (overlayActive) Modifier.clearAndSetSemantics {} else Modifier) {
                    ClockDisplay(
                        preferences = preferences,
                        reading = current.reading,
                        palette = clockPalette,
                        sceneMode = sceneMode,
                        visible = visible,
                        interactive = !overlayActive,
                        animate = visible && canAnimate && current.consecutiveTick,
                        companionMotion = visible && canAnimate,
                        stacked = stacked,
                        onOpenSettings = { settingsOpen = true },
                    )
                }
                SettingsOverlay(
                    visibility = overlayVisibility,
                    stacked = stacked,
                    animate = canAnimate,
                    onDismiss = { settingsOpen = false },
                ) { panelModifier ->
                    SettingsScreen(
                        preferences = preferences,
                        reading = current.reading,
                        clockPalette = clockPalette,
                        sceneMode = sceneMode,
                        inSession = inSession,
                        stacked = stacked,
                        onBack = { settingsOpen = false },
                        onSession = {
                            sessionEnd = if (inSession) 0L else SystemClock.elapsedRealtime() + DESK_SESSION_MS
                            if (!inSession) settingsOpen = false
                        },
                        musicVolume = musicVolume,
                        onMusicVolumeChange = { musicVolumePreview = MusicVolumePreview(it) },
                        onMusicVolumeChangeFinished = {
                            musicVolumePreview?.let { pending ->
                                coroutineScope.launch {
                                    val saved = savePreferences { it.withMusicVolume(musicSource, pending.value) }
                                    if (musicVolumePreview === pending) {
                                        musicVolumePreview = if (saved) MusicVolumePreview(pending.value, saved = true) else null
                                    }
                                }
                            }
                        },
                        update = { transform -> coroutineScope.launch { savePreferences(transform) } },
                        modifier = panelModifier,
                    )
                }
            }
        }
    }

    private suspend fun savePreferences(transform: (ClockPreferences) -> ClockPreferences): Boolean {
        return try {
            clockSettings.update(transform)
            true
        } catch (_: IOException) {
            Toast.makeText(this, "Could not save settings", Toast.LENGTH_SHORT).show()
            false
        }
    }

    @Composable
    private fun WindowBehavior(lightBars: Boolean, keepAwake: Boolean, dim: Boolean) {
        SideEffect {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.isAppearanceLightStatusBars = lightBars
            controller.isAppearanceLightNavigationBars = lightBars
        }
        DisposableEffect(Unit) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
        }
        DisposableEffect(keepAwake) {
            if (keepAwake) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
        }
        DisposableEffect(dim) {
            setWindowBrightness(if (dim) 0.08f else INHERIT_BRIGHTNESS)
            onDispose { setWindowBrightness(INHERIT_BRIGHTNESS) }
        }
    }

    private fun readSystemMotion(): Boolean =
        Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f

    private fun setWindowBrightness(level: Float) {
        if (window.attributes.screenBrightness == level) return
        val attributes = window.attributes
        attributes.screenBrightness = level
        window.attributes = attributes
    }
}

private data class DisplayedTime(val reading: ClockReading, val consecutiveTick: Boolean)

private class MusicVolumePreview(val value: Int, val saved: Boolean = false)

data class ClockPalette(
    val dark: Boolean,
    val background: Color,
    val text: Color,
    val muted: Color,
    val panel: Color,
    val outline: Color,
    val accent: Color,
    val onAccent: Color,
    val filament: Color,
    val glow: Color,
) {
    fun scheme() = if (dark) {
        darkColorScheme(
            background = background, onBackground = text, surface = background, onSurface = text,
            onSurfaceVariant = muted, primary = accent, onPrimary = onAccent,
            secondaryContainer = panel, onSecondaryContainer = text, outline = outline,
        )
    } else {
        lightColorScheme(
            background = background, onBackground = text, surface = background, onSurface = text,
            onSurfaceVariant = muted, primary = accent, onPrimary = onAccent,
            secondaryContainer = panel, onSecondaryContainer = text, outline = outline,
        )
    }
}

private fun paletteFor(choice: ThemeChoice, dark: Boolean, bedside: Boolean): ClockPalette = when {
    bedside -> ClockPalette(
        true, Color.Black, Color(0xFFBE8E6D), Color(0xFFAD876E), Color(0xFF18100C),
        Color(0xFF442D20), Color(0xFFE1AC86), Color(0xFF21150D), Color(0xFFBE8E6D), Color(0xFFC6652A),
    )
    dark -> ClockPalette(
        true, Color.Black, Color(0xFFF1F1EC), Color(0xFFB2B7AE), Color(0xFF171D19),
        Color(0xFF48564D), Color(0xFFB1D4BA), Color(0xFF1B3124), Color(0xFFFFAB65), Color(0xFFE36F35),
    )
    else -> ClockPalette(
        false, if (choice == ThemeChoice.White) Color.White else Color(0xFFF4F1E7),
        Color(0xFF242A24), Color(0xFF515E55), Color(0xFFE7E9E0),
        Color(0xFF899489), Color(0xFF315F49), Color(0xFFF7FFF8), Color(0xFF883F1C), Color(0xFFD68354),
    )
}

