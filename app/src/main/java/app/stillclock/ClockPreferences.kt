package app.stillclock

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

enum class Face(val label: String) { Basic("Basic"), Flip("Flip"), Filament("Filament") }
enum class ThemeChoice(val label: String) {
    System("System"), Light("Light"), White("White"), Dark("Dark")
}
enum class Scene(val label: String) { Snow("Snow"), Leaves("Leaves"), Rain("Rain") }
enum class Motion(val label: String) { Off("Off"), Still("Still"), Animated("Animated") }
enum class DensityChoice(val label: String) { Gentle("Gentle"), Full("Full") }
enum class ParticleSize(val label: String, val scale: Float) {
    Small("Small", .65f), Medium("Medium", 1f), Large("Large", 1.6f)
}
enum class TimeFormat(val label: String) { System("System"), Twelve("12-hour"), TwentyFour("24-hour") }
enum class DateStyle(val label: String, val pattern: String? = null) {
    Off("Off"),
    System("System"),
    MonthFirst("MM/DD/YYYY", "MM/dd/uuuu"),
    DayFirst("DD/MM/YYYY", "dd/MM/uuuu"),
    Dotted("DD.MM.YYYY", "dd.MM.uuuu"),
    Iso("YYYY-MM-DD", "uuuu-MM-dd"),
    MonthName("31 Jan 2026", "d MMM uuuu"),
    Weekday("Sat, Jan 31", "EEE, MMM d"),
}
enum class Animal(val label: String) { Cat("Cat"), Dog("Dog"), Bird("Bird"), Fox("Fox") }
enum class AnimalSize(val label: String, val widthDp: Int) {
    Small("Small", 94), Medium("Medium", 124), Large("Large", 168)
}

enum class AnimalWalkSpeed(val label: String, val crossingSeconds: Float) {
    Slow("Slow", 12f), Normal("Normal", 9f), Fast("Fast", 6f)
}

enum class AnimalWakeInterval(val label: String, val restMillis: Long) {
    ThirtySeconds("30 sec", 30_000L),
    OneMinute("1 min", 60_000L),
    TwoMinutes("2 min", 120_000L),
    FiveMinutes("5 min", 300_000L),
    TenMinutes("10 min", 600_000L),
}

val digitScaleRange = 60..140
data class DigitScale(val width: Int = 100, val height: Int = 100)
enum class AwakePolicy(val label: String) { System("System timeout"), Charging("While charging") }

enum class MusicSource(val label: String) {
    Off("Off"),
    Stillwater("Stillwater Keys"),
    Evening("Evening Strings"),
    Rain("Gentle Rain"),
    Local("From device"),
}

internal val musicVolumeRange = 0..100
private const val DEFAULT_BUILT_IN_MUSIC_VOLUME = 58
private const val DEFAULT_LOCAL_MUSIC_VOLUME = 24

data class ClockPreferences(
    val face: Face = Face.Basic,
    val theme: ThemeChoice = ThemeChoice.System,
    val scene: Scene = Scene.Snow,
    val motion: Motion = Motion.Off,
    val density: DensityChoice = DensityChoice.Gentle,
    val timeFormat: TimeFormat = TimeFormat.System,
    val seconds: Boolean = false,
    val awake: AwakePolicy = AwakePolicy.System,
    val bedside: Boolean = false,
    val reduceMotion: Boolean = false,
    val snowSize: ParticleSize = ParticleSize.Medium,
    val leafSize: ParticleSize = ParticleSize.Medium,
    val physicalRotation: Boolean = true,
    val dateStyle: DateStyle = DateStyle.Off,
    val digitScale: DigitScale = DigitScale(),
    val animal: Animal = Animal.Cat,
    val animalSize: AnimalSize = AnimalSize.Medium,
    val animalWalks: Boolean = true,
    val animalWalkSpeed: AnimalWalkSpeed = AnimalWalkSpeed.Normal,
    val animalWakeInterval: AnimalWakeInterval = AnimalWakeInterval.TwoMinutes,
    val musicSource: MusicSource = MusicSource.Off,
    val localMusicUri: String? = null,
    val localMusicName: String? = null,
    val builtInMusicVolume: Int = DEFAULT_BUILT_IN_MUSIC_VOLUME,
    val localMusicVolume: Int = DEFAULT_LOCAL_MUSIC_VOLUME,
) {
    val musicVolume: Int
        get() = if (musicSource == MusicSource.Local) localMusicVolume else builtInMusicVolume

    fun withMusicVolume(source: MusicSource, volume: Int): ClockPreferences = when (source) {
        MusicSource.Stillwater, MusicSource.Evening, MusicSource.Rain -> copy(builtInMusicVolume = volume)
        MusicSource.Local -> copy(localMusicVolume = volume)
        MusicSource.Off -> this
    }

    val particleSize: ParticleSize
        get() = when (scene) {
            Scene.Snow -> snowSize
            Scene.Leaves -> leafSize
            Scene.Rain -> ParticleSize.Medium
        }
}

private val Context.clockDataStore by preferencesDataStore("still_clock")

class ClockSettings(context: Context) {
    private val store = context.applicationContext.clockDataStore
    val preferences = store.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map(::read)
        .distinctUntilChanged()

    suspend fun update(transform: (ClockPreferences) -> ClockPreferences) {
        store.edit { values ->
            val next = transform(read(values))
            values[Keys.face] = next.face.name
            values[Keys.theme] = next.theme.name
            values[Keys.scene] = next.scene.name
            values[Keys.motion] = next.motion.name
            values[Keys.density] = next.density.name
            values[Keys.format] = next.timeFormat.name
            values[Keys.seconds] = next.seconds
            values[Keys.awake] = next.awake.name
            values[Keys.bedside] = next.bedside
            values[Keys.reduceMotion] = next.reduceMotion
            values[Keys.snowSize] = next.snowSize.name
            values[Keys.leafSize] = next.leafSize.name
            values[Keys.physicalRotation] = next.physicalRotation
            values[Keys.dateStyle] = next.dateStyle.name
            values[Keys.digitWidth] = next.digitScale.width.coerceIn(digitScaleRange)
            values[Keys.digitHeight] = next.digitScale.height.coerceIn(digitScaleRange)
            values[Keys.animal] = next.animal.name
            values[Keys.animalSize] = next.animalSize.name
            values[Keys.animalWalks] = next.animalWalks
            values[Keys.animalWalkSpeed] = next.animalWalkSpeed.name
            values[Keys.animalWakeInterval] = next.animalWakeInterval.name
            values[Keys.musicSource] = next.musicSource.name
            values[Keys.builtInMusicVolume] = next.builtInMusicVolume.coerceIn(musicVolumeRange)
            values[Keys.localMusicVolume] = next.localMusicVolume.coerceIn(musicVolumeRange)
            next.localMusicUri?.let { values[Keys.localMusicUri] = it } ?: values.remove(Keys.localMusicUri)
            next.localMusicName?.let { values[Keys.localMusicName] = it } ?: values.remove(Keys.localMusicName)
        }
    }

    private fun read(values: Preferences) = ClockPreferences(
        face = readEnum(values[Keys.face], Face.Basic),
        theme = readEnum(values[Keys.theme], ThemeChoice.System),
        scene = readEnum(values[Keys.scene], Scene.Snow),
        motion = readEnum(values[Keys.motion], Motion.Off),
        density = readEnum(values[Keys.density], DensityChoice.Gentle),
        timeFormat = readEnum(values[Keys.format], TimeFormat.System),
        seconds = values[Keys.seconds] ?: false,
        awake = readEnum(values[Keys.awake], AwakePolicy.System),
        bedside = values[Keys.bedside] ?: false,
        reduceMotion = values[Keys.reduceMotion] ?: false,
        snowSize = readEnum(values[Keys.snowSize], ParticleSize.Medium),
        leafSize = readEnum(values[Keys.leafSize], ParticleSize.Medium),
        physicalRotation = values[Keys.physicalRotation] ?: true,
        dateStyle = readEnum(values[Keys.dateStyle], DateStyle.Off),
        digitScale = DigitScale(
            width = (values[Keys.digitWidth] ?: 100).coerceIn(digitScaleRange),
            height = (values[Keys.digitHeight] ?: 100).coerceIn(digitScaleRange),
        ),
        animal = readEnum(values[Keys.animal], Animal.Cat),
        animalSize = readEnum(values[Keys.animalSize], AnimalSize.Medium),
        animalWalks = values[Keys.animalWalks] ?: true,
        animalWalkSpeed = readEnum(values[Keys.animalWalkSpeed], AnimalWalkSpeed.Normal),
        animalWakeInterval = readEnum(values[Keys.animalWakeInterval], AnimalWakeInterval.TwoMinutes),
        musicSource = readEnum(values[Keys.musicSource], MusicSource.Off),
        builtInMusicVolume = (values[Keys.builtInMusicVolume] ?: DEFAULT_BUILT_IN_MUSIC_VOLUME).coerceIn(musicVolumeRange),
        localMusicVolume = (values[Keys.localMusicVolume] ?: DEFAULT_LOCAL_MUSIC_VOLUME).coerceIn(musicVolumeRange),
        localMusicUri = values[Keys.localMusicUri],
        localMusicName = values[Keys.localMusicName],
    )

    private inline fun <reified E : Enum<E>> readEnum(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default

    private object Keys {
        val face = stringPreferencesKey("face")
        val theme = stringPreferencesKey("theme")
        val scene = stringPreferencesKey("scene")
        val motion = stringPreferencesKey("motion")
        val density = stringPreferencesKey("density")
        val format = stringPreferencesKey("format")
        val seconds = booleanPreferencesKey("seconds")
        val awake = stringPreferencesKey("awake")
        val bedside = booleanPreferencesKey("bedside")
        val reduceMotion = booleanPreferencesKey("reduce_motion")
        val snowSize = stringPreferencesKey("snow_size")
        val leafSize = stringPreferencesKey("leaf_size")
        val physicalRotation = booleanPreferencesKey("physical_rotation")
        val dateStyle = stringPreferencesKey("date_style")
        val digitWidth = intPreferencesKey("digit_width")
        val digitHeight = intPreferencesKey("digit_height")
        val animal = stringPreferencesKey("animal")
        val animalSize = stringPreferencesKey("animal_size")
        val animalWalks = booleanPreferencesKey("animal_walks")
        val animalWalkSpeed = stringPreferencesKey("animal_walk_speed")
        val animalWakeInterval = stringPreferencesKey("animal_wake_interval")
        val musicSource = stringPreferencesKey("music_source")
        val builtInMusicVolume = intPreferencesKey("built_in_music_volume")
        val localMusicVolume = intPreferencesKey("local_music_volume")
        val localMusicUri = stringPreferencesKey("local_music_uri")
        val localMusicName = stringPreferencesKey("local_music_name")
    }
}

