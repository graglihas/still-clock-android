package app.stillclock

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val SETTINGS_TIMEOUT_MS = 4_000L
private const val LEDGE_HEIGHT_RATIO = .43f
private val clockBottomPadding = AnimalSize.Large.widthDp.dp * LEDGE_HEIGHT_RATIO + 18.dp

@Composable
fun ClockDisplay(
    preferences: ClockPreferences,
    reading: ClockReading,
    palette: ClockPalette,
    sceneMode: Motion,
    visible: Boolean,
    interactive: Boolean,
    animate: Boolean,
    companionMotion: Boolean,
    stacked: Boolean,
    onOpenSettings: () -> Unit,
) {
    var settingsVisible by remember { mutableStateOf(false) }
    var touchCount by remember { mutableIntStateOf(0) }
    val timeout = LocalAccessibilityManager.current?.calculateRecommendedTimeoutMillis(
        SETTINGS_TIMEOUT_MS, containsIcons = true, containsControls = true,
    ) ?: SETTINGS_TIMEOUT_MS
    LaunchedEffect(visible, interactive, touchCount, timeout) {
        if (visible && interactive && settingsVisible) delay(timeout)
        settingsVisible = false
    }
    val ledgeHeight = preferences.animalSize.widthDp.dp * LEDGE_HEIGHT_RATIO

    Box(
        Modifier.fillMaxSize()
            .background(palette.background)
            .pointerInput(visible, interactive) {
                if (!visible || !interactive) return@pointerInput
                detectTapGestures {
                    settingsVisible = true
                    touchCount++
                }
            },
    ) {
        MoodScene(
            preferences.scene, sceneMode, preferences.density, preferences.particleSize, palette, visible,
        )
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            ClockFace(
                face = preferences.face,
                reading = reading,
                palette = palette,
                animate = animate,
                stacked = stacked,
                digitScale = preferences.digitScale,
                modifier = Modifier.fillMaxSize().padding(
                    start = 18.dp, end = 18.dp,
                    top = if (reading.dateLabel.isEmpty()) 43.dp else 54.dp,
                    bottom = clockBottomPadding,
                ).clearAndSetSemantics {
                    contentDescription = reading.spokenTime
                    onClick(label = "Open settings") {
                        onOpenSettings()
                        true
                    }
                },
            )
            if (reading.dateLabel.isNotEmpty()) {
                Text(
                    reading.dateLabel,
                    color = palette.muted,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(AbsoluteAlignment.TopLeft).fillMaxWidth(.79f)
                        .absolutePadding(left = 20.dp, top = 19.dp),
                )
            }
            CompanionScene(
                animal = preferences.animal, animalSize = preferences.animalSize,
                palette = palette, mayWalk = companionMotion,
                automaticWalks = preferences.animalWalks,
                walkSpeed = preferences.animalWalkSpeed,
                wakeInterval = preferences.animalWakeInterval,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .absolutePadding(left = 11.dp, right = 11.dp, bottom = 11.dp).height(ledgeHeight),
            )
            if (settingsVisible && interactive) {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 12.dp),
                ) {
                    Box(
                        Modifier.size(36.dp).background(palette.panel, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_settings), contentDescription = "Settings",
                            tint = palette.muted, modifier = Modifier.size(21.dp),
                        )
                    }
                }
            }
        }
    }
}
