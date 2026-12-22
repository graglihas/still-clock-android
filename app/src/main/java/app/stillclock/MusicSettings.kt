package app.stillclock

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun MusicSettings(
    preferences: ClockPreferences,
    update: ((ClockPreferences) -> ClockPreferences) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val resolver = context.contentResolver
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val contract = remember { LocalAudioDocument() }
    val picker = rememberLauncherForActivityResult(contract) { uri ->
        if (uri != null) {
            try {
                resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                scope.launch {
                    val name = withContext(Dispatchers.IO) { audioFileName(resolver, uri) }
                    update {
                        it.copy(
                            musicSource = MusicSource.Local,
                            localMusicUri = uri.toString(),
                            localMusicName = name,
                        )
                    }
                    error = null
                }
            } catch (_: SecurityException) {
                error = "Couldn’t keep access to this audio file. Choose another file."
            }
        }
    }
    val openPicker: () -> Unit = {
        error = null
        try {
            picker.launch(arrayOf("audio/*"))
        } catch (_: ActivityNotFoundException) {
            error = "The Android file picker is unavailable."
        }
    }
    ChoiceRow("Track", MusicSource.entries, preferences.musicSource, MusicSource::label) { source ->
        if (source == MusicSource.Local && preferences.localMusicUri == null) {
            openPicker()
        } else {
            error = null
            update { it.copy(musicSource = source) }
        }
    }
    if (preferences.musicSource == MusicSource.Local) {
        preferences.localMusicName?.let { name ->
            Text(
                name,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        OutlinedButton(onClick = openPicker) { Text("Choose audio file") }
    }
    error?.let {
        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}

private class LocalAudioDocument : ActivityResultContracts.OpenDocument() {
    override fun createIntent(context: Context, input: Array<String>): Intent =
        super.createIntent(context, input)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .putExtra(Intent.EXTRA_LOCAL_ONLY, true)
}

private fun audioFileName(resolver: ContentResolver, uri: Uri): String =
    runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()?.takeIf(String::isNotBlank) ?: "Selected audio file"