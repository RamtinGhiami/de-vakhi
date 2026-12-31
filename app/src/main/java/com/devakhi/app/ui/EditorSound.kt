package com.devakhi.app.ui

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.Fa
import com.devakhi.app.core.Sounds
import com.devakhi.app.core.Store
import com.devakhi.app.ui.design.ChoiceChips
import com.devakhi.app.ui.design.SecondaryButton
import com.devakhi.app.ui.design.SettingRow
import com.devakhi.app.ui.design.SunSlider
import com.devakhi.app.ui.design.SwitchRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private val fades = listOf(
    0 to "از اول بلند", 15 to "۱۵ ثانیه", 30 to "۳۰ ثانیه", 60 to "۱ دقیقه", 120 to "۲ دقیقه",
)

internal fun soundSummary(alarm: Alarm): String {
    val name = if (alarm.sound == Sounds.CUSTOM) alarm.customSoundName ?: "آهنگ خودت" else Sounds.byKey(alarm.sound).title
    return "$name · ${Fa.num(alarm.volume)}٪" + if (alarm.vibrate) " · لرزش" else ""
}

@Composable
internal fun EditorSoundContent(
    draft: Alarm,
    update: EditorUpdate,
    /** The key of the sound that is being previewed. */
    playing: String?,
    onPlay: (String?) -> Unit,
    importing: Boolean,
    onPickFile: () -> Unit,
) {
    val custom = draft.sound == Sounds.CUSTOM
    SunSlider(
        title = "بلندی صدا",
        valueText = "${Fa.num(draft.volume)}٪",
        value = draft.volume,
        range = 10..100,
        step = 5,
        onChange = { volume -> update { it.copy(volume = volume) } },
    )
    Text("کم‌کم بلند بشه", style = MaterialTheme.typography.titleMedium)
    ChoiceChips(fades, draft.fadeInSeconds, { seconds -> update { it.copy(fadeInSeconds = seconds) } })
    SwitchRow("لرزش", checked = draft.vibrate, onCheckedChange = { on -> update { it.copy(vibrate = on) } })
    Column {
        if (draft.customSoundFile != null) {
            val name = draft.customSoundName ?: "آهنگ خودت"
            EditorSoundRow(name, "از فایل‌های گوشی", custom, playing == Sounds.CUSTOM, {
                onPlay(if (playing == Sounds.CUSTOM) null else Sounds.CUSTOM)
            }) { update { it.copy(sound = Sounds.CUSTOM) } }
        }
        Sounds.all.forEach { sound ->
            EditorSoundRow(sound.title, sound.hint, !custom && draft.sound == sound.key, playing == sound.key, {
                onPlay(if (playing == sound.key) null else sound.key)
            }) { update { it.copy(sound = sound.key) } }
        }
    }
    SecondaryButton(
        if (importing) "دارم کپیش می‌کنم…" else "از فایل‌های گوشی",
        onPickFile,
        Modifier.fillMaxWidth(),
        enabled = !importing,
    )
}

@Composable
private fun EditorSoundRow(
    title: String,
    hint: String,
    isSelected: Boolean,
    playing: Boolean,
    onPlay: () -> Unit,
    onSelect: () -> Unit,
) {
    SettingRow(
        title,
        summary = hint,
        modifier = Modifier.semantics { selected = isSelected },
        onClick = onSelect,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isSelected) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onPlay) {
                    Icon(
                        if (playing) Icons.Default.Close else Icons.Default.PlayArrow,
                        contentDescription = if (playing) "قطع کردن $title" else "شنیدن $title",
                    )
                }
            }
        },
    )
}

internal class ImportedSound(val file: String, val name: String)

private const val CUSTOM_PREFIX = "custom_"
private const val MAX_SOUND_BYTES = 30L * 1024 * 1024

/** Copies a sound into the app, because the original may be locked away or deleted by morning. */
internal suspend fun importSound(context: Context, uri: Uri): ImportedSound? = withContext(Dispatchers.IO) {
    val target = File(Store.soundsDir(), CUSTOM_PREFIX + System.currentTimeMillis())
    try {
        copyLimited(context, uri, target)
        if (!hasAudio(target)) throw IOException("no audio track")
        ImportedSound(target.name, displayName(context, uri) ?: "آهنگ خودت")
    } catch (e: Exception) {
        // Providers of other apps throw all kinds of exceptions.
        Log.w("EditorSound", "cannot import", e)
        target.delete()
        null
    }
}

private fun copyLimited(context: Context, uri: Uri, target: File) {
    val input = context.contentResolver.openInputStream(uri) ?: throw IOException("cannot open")
    input.use { from ->
        target.outputStream().use { to ->
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val read = from.read(buffer)
                if (read < 0) break
                total += read
                // The size that a provider reports is optional and may be wrong, so count.
                if (total > MAX_SOUND_BYTES) throw IOException("too large")
                to.write(buffer, 0, read)
            }
        }
    }
}

private fun hasAudio(file: File): Boolean {
    val media = MediaMetadataRetriever()
    return try {
        media.setDataSource(file.path)
        media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) != null
    } finally {
        media.release()
    }
}

private fun displayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0)?.substringBeforeLast('.') else null
    }
}.getOrNull()

/** Deletes copied sounds that no alarm uses any more, including those of abandoned edits. */
internal fun deleteUnusedSounds() {
    val state = Store.state.value
    val users = state.alarms + state.queue + listOfNotNull(state.session?.alarm, state.pendingTest)
    val used = users.mapNotNull { it.customSoundFile }.toSet()
    Store.soundsDir().listFiles()
        ?.filter { it.name.startsWith(CUSTOM_PREFIX) && it.name !in used }
        ?.forEach { it.delete() }
}
