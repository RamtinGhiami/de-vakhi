package com.devakhi.app.core

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/**
 * The app's only storage: one JSON file in device-protected storage, so that alarms are readable
 * after a reboot and before the first unlock.
 */
@SuppressLint("StaticFieldLeak")
object Store {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }
    private val flow = MutableStateFlow(AppState())
    private var dir: File? = null

    val state: StateFlow<AppState> = flow

    @Synchronized
    fun init(context: Context) {
        if (dir != null) return
        val root = context.createDeviceProtectedStorageContext().filesDir
        dir = root
        flow.value = load(root)
    }

    /** Copies of the user's own sounds live here, readable before the first unlock. */
    fun soundsDir(): File = File(checkNotNull(dir), "sounds").apply { mkdirs() }

    /** Reference pictures of the photo mission. */
    fun photosDir(): File = File(checkNotNull(dir), "photos").apply { mkdirs() }

    @Synchronized
    fun update(change: (AppState) -> AppState): AppState {
        val next = change(flow.value)
        if (next != flow.value) {
            flow.value = next
            write(next)
        }
        return next
    }

    private fun main(root: File) = File(root, "state.json")
    private fun backup(root: File) = File(root, "state.backup.json")

    private fun load(root: File): AppState {
        val main = main(root)
        val backup = backup(root)
        val existed = main.exists() || backup.exists()
        if (!existed) return Presets.firstState()
        return read(main) ?: read(backup) ?: Presets.firstState().copy(dataLost = true)
    }

    private fun read(file: File): AppState? = runCatching {
        json.decodeFromString<AppState>(file.readText())
    }.onFailure { Log.e("Store", "cannot read ${file.name}", it) }.getOrNull()

    private fun write(state: AppState) {
        val root = dir ?: return
        val bytes = json.encodeToString(state).encodeToByteArray()
        for (file in listOf(main(root), backup(root))) {
            try {
                replace(file, bytes)
            } catch (e: IOException) {
                // The state in memory is still right, so ringing must go on.
                Log.e("Store", "cannot write ${file.name}", e)
            }
        }
    }

    /** A crash or power cut leaves either the old file or the new one, never half of one. */
    private fun replace(file: File, bytes: ByteArray) {
        val fresh = File(file.path + ".new")
        FileOutputStream(fresh).use {
            it.write(bytes)
            it.fd.sync()
        }
        Files.move(fresh.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
    }

    @androidx.annotation.VisibleForTesting
    @Synchronized
    fun resetForTest() {
        dir = null
        flow.value = AppState()
    }
}
