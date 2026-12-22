package app.stillclock

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import kotlin.math.roundToInt

private const val PANEL_ENTER_MS = 260
private const val PANEL_EXIT_MS = 210

@Composable
fun SettingsOverlay(
    visibility: MutableTransitionState<Boolean>,
    stacked: Boolean,
    animate: Boolean,
    onDismiss: () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    val panelEnter = when {
        !animate -> EnterTransition.None
        stacked -> slideInVertically(tween(PANEL_ENTER_MS)) { it }
        else -> slideInHorizontally(tween(PANEL_ENTER_MS)) { it }
    }
    val panelExit = when {
        !animate -> ExitTransition.None
        stacked -> slideOutVertically(tween(PANEL_EXIT_MS)) { it }
        else -> slideOutHorizontally(tween(PANEL_EXIT_MS)) { it }
    }
    val scrimEnter = if (animate) fadeIn(tween(PANEL_ENTER_MS)) else EnterTransition.None
    val scrimExit = if (animate) fadeOut(tween(PANEL_EXIT_MS)) else ExitTransition.None
    AnimatedVisibility(
        visibleState = visibility,
        modifier = Modifier.fillMaxSize(),
        enter = EnterTransition.None,
        exit = ExitTransition.None,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            Box(
                Modifier.matchParentSize().animateEnterExit(scrimEnter, scrimExit)
                    .background(Color.Black.copy(alpha = .36f))
                    .clickable(
                        interactionSource = null,
                        indication = null,
                        onClickLabel = "Dismiss settings",
                        onClick = onDismiss,
                    )
                    .semantics { contentDescription = "Outside settings" },
            )
            val pane = if (stacked) {
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(.58f)
            } else {
                Modifier.align(AbsoluteAlignment.CenterRight)
                    .width(minOf(maxWidth * .62f, 440.dp)).fillMaxHeight()
            }
            content(pane.animateEnterExit(panelEnter, panelExit))
        }
    }
}

@Composable
fun SettingsScreen(
    preferences: ClockPreferences,
    reading: ClockReading,
    clockPalette: ClockPalette,
    sceneMode: Motion,
    inSession: Boolean,
    stacked: Boolean,
    onBack: () -> Unit,
    onSession: () -> Unit,
    musicVolume: Int,
    onMusicVolumeChange: (Int) -> Unit,
    onMusicVolumeChangeFinished: () -> Unit,
    update: ((ClockPreferences) -> ClockPreferences) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    var width by remember(preferences.digitScale.width) { mutableIntStateOf(preferences.digitScale.width) }
    var height by remember(preferences.digitScale.height) { mutableIntStateOf(preferences.digitScale.height) }
    val innerCorner = 24.dp
    val shape = when {
        stacked -> RoundedCornerShape(topStart = innerCorner, topEnd = innerCorner)
        LocalLayoutDirection.current == LayoutDirection.Ltr ->
            RoundedCornerShape(topStart = innerCorner, bottomStart = innerCorner)
        else -> RoundedCornerShape(topEnd = innerCorner, bottomEnd = innerCorner)
    }
    Surface(
        color = scheme.background,
        shape = shape,
        shadowElevation = 12.dp,
        modifier = modifier.semantics { paneTitle = "Clock settings" },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Row(
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Clock settings",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                Button(onClick = onBack, modifier = Modifier.padding(start = 12.dp)) { Text("Done") }
            }
            Column(
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth()
                    .verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    Modifier.fillMaxWidth().height(if (stacked) 170.dp else 142.dp).clip(RoundedCornerShape(22.dp))
                        .background(clockPalette.background).clearAndSetSemantics {
                            contentDescription = "Clock preview, " + reading.spokenTime
                        },
                ) {
                    val previewMode = if (sceneMode == Motion.Off) Motion.Off else Motion.Still
                    MoodScene(preferences.scene, previewMode, preferences.density,
                        preferences.particleSize, clockPalette, running = false)
                    ClockFace(
                        preferences.face, reading, clockPalette, animate = false,
                        stacked = stacked, digitScale = DigitScale(width, height),
                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 14.dp),
                    )
                }
                SettingsPanel("Appearance") {
                    ChoiceRow("Clock face", Face.entries, preferences.face, Face::label) { face ->
                        update { it.copy(face = face) }
                    }
                    ChoiceRow("Color theme", ThemeChoice.entries, preferences.theme, ThemeChoice::label) { theme ->
                        update { it.copy(theme = theme) }
                    }
                    ScaleSlider("Digit width", width, { width = it }) {
                        val value = width
                        update { it.copy(digitScale = it.digitScale.copy(width = value)) }
                    }
                    ScaleSlider("Digit height", height, { height = it }) {
                        val value = height
                        update { it.copy(digitScale = it.digitScale.copy(height = value)) }
                    }
                }
                SettingsPanel("Animal") {
                    ChoiceRow("Companion", Animal.entries, preferences.animal, Animal::label) { animal ->
                        update { it.copy(animal = animal) }
                    }
                    ChoiceRow("Animal size", AnimalSize.entries, preferences.animalSize, AnimalSize::label) { size ->
                        update { it.copy(animalSize = size) }
                    }
                    ChoiceRow("Walking speed", AnimalWalkSpeed.entries, preferences.animalWalkSpeed, AnimalWalkSpeed::label) { speed ->
                        update { it.copy(animalWalkSpeed = speed) }
                    }
                    SettingSwitch("Occasional walks", preferences.animalWalks) { walks ->
                        update { it.copy(animalWalks = walks) }
                    }
                    ChoiceRow(
                        "Automatic wake interval", AnimalWakeInterval.entries,
                        preferences.animalWakeInterval, AnimalWakeInterval::label,
                    ) { interval ->
                        update { it.copy(animalWakeInterval = interval) }
                    }
                }
                SettingsPanel("Background") {
                    ChoiceRow("Scene", Scene.entries, preferences.scene, Scene::label) { scene ->
                        update { it.copy(scene = scene) }
                    }
                    ChoiceRow("Motion", Motion.entries, preferences.motion, Motion::label) { motion ->
                        update { it.copy(motion = motion) }
                    }
                    if (preferences.motion == Motion.Animated && sceneMode == Motion.Still) {
                        Text("Animation is paused by a power or motion setting.",
                            color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    ChoiceRow("Amount", DensityChoice.entries, preferences.density, DensityChoice::label) { amount ->
                        update { it.copy(density = amount) }
                    }
                    val selectedScene = preferences.scene
                    if (selectedScene != Scene.Rain) {
                        ChoiceRow(
                            if (selectedScene == Scene.Snow) "Snowflake size" else "Leaf size",
                            ParticleSize.entries, preferences.particleSize, ParticleSize::label,
                        ) { size ->
                            update {
                                if (selectedScene == Scene.Snow) it.copy(snowSize = size)
                                else it.copy(leafSize = size)
                            }
                        }
                    }
                }
                SettingsPanel("Background music") {
                    MusicSettings(preferences, update)
                    if (preferences.musicSource != MusicSource.Off) {
                        PercentSlider(
                            label = "Volume",
                            value = musicVolume,
                            range = musicVolumeRange,
                            onChange = onMusicVolumeChange,
                            onChangeFinished = onMusicVolumeChangeFinished,
                        )
                    }
                }
                SettingsPanel("Time and display") {
                    ChoiceRow("Date format", DateStyle.entries, preferences.dateStyle, DateStyle::label) { dateStyle ->
                        update { it.copy(dateStyle = dateStyle) }
                    }
                    ChoiceRow("Time format", TimeFormat.entries, preferences.timeFormat, TimeFormat::label) { format ->
                        update { it.copy(timeFormat = format) }
                    }
                    SettingSwitch("Show seconds", preferences.seconds) { seconds ->
                        update { it.copy(seconds = seconds) }
                    }
                    SettingSwitch(
                        "Follow phone rotation",
                        preferences.physicalRotation,
                        "Rotates the clock even when Android Auto-rotate is off.",
                    ) { physicalRotation ->
                        update { it.copy(physicalRotation = physicalRotation) }
                    }
                    ChoiceRow("Keep screen on", AwakePolicy.entries, preferences.awake, AwakePolicy::label) { awake ->
                        update { it.copy(awake = awake) }
                    }
                    OutlinedButton(onClick = onSession) {
                        Text(if (inSession) "End 30-minute session" else "Start 30-minute session")
                    }
                    SettingSwitch("Bedside mode", preferences.bedside, "Dims the clock and pauses motion.") { bedside ->
                        update { it.copy(bedside = bedside) }
                    }
                    SettingSwitch("Reduce motion", preferences.reduceMotion, "Pauses moving backgrounds, digit flips, and animal walks.") { reduce ->
                        update { it.copy(reduceMotion = reduce) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsPanel(title: String, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = scheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = .5f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, color = scheme.primary, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
internal fun <T> ChoiceRow(
    label: String,
    choices: List<T>,
    selected: T,
    name: (T) -> String,
    onClick: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            choices.forEach { choice ->
                FilterChip(
                    selected = choice == selected,
                    onClick = { onClick(choice) },
                    label = { Text(name(choice)) },
                    shape = RoundedCornerShape(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ScaleSlider(label: String, value: Int, onChange: (Int) -> Unit, onChangeFinished: () -> Unit) {
    PercentSlider(
        label, value, digitScaleRange, onChange, onChangeFinished,
        steps = (digitScaleRange.last - digitScaleRange.first) / 5 - 1,
    )
}

@Composable
private fun PercentSlider(
    label: String,
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
    onChangeFinished: () -> Unit,
    steps: Int = 0,
) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text("$value%", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            onValueChangeFinished = onChangeFinished,
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = steps,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        )
    }
}

@Composable
private fun SettingSwitch(
    label: String,
    selected: Boolean,
    description: String? = null,
    onClick: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(selected, role = Role.Switch, onValueChange = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (description != null) {
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = selected, onCheckedChange = null)
    }
}

