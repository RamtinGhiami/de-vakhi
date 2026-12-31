package com.devakhi.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.MissionConfig
import com.devakhi.app.core.MissionType
import com.devakhi.app.core.Sounds
import com.devakhi.app.core.Store
import com.devakhi.app.engine.Engine
import com.devakhi.app.engine.RingPlayer
import com.devakhi.app.missions.BarcodeScanner
import com.devakhi.app.missions.MissionHost
import com.devakhi.app.missions.MissionScope
import com.devakhi.app.missions.MissionSupport
import com.devakhi.app.missions.title
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A change to the draft. Sections send changes, not whole alarms, so that two at once both count. */
internal typealias EditorUpdate = ((Alarm) -> Alarm) -> Unit

@Composable
fun EditorScreen(initial: Alarm, onClose: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val messages = LocalMessages.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()

    var draft by rememberSaveable(stateSaver = AlarmSaver) { mutableStateOf(initial) }
    val update: EditorUpdate = { change -> draft = change(draft) }
    var openMission by rememberSaveable { mutableStateOf<MissionType?>(null) }
    var trying by rememberSaveable { mutableStateOf<MissionType?>(null) }
    var scanning by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }

    // Permissions can also change in the phone's settings, so they are read again on every resume.
    var permissionCheck by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        permissionCheck++
        onPauseOrDispose { }
    }
    var asked by rememberSaveable { mutableStateOf<String?>(null) }
    var mayBeBlocked by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionCheck++
        val name = asked
        asked = null
        if (granted) {
            val unscanned = draft.missions.any { it.type == MissionType.BARCODE && it.barcode == null }
            if (name == Manifest.permission.CAMERA && unscanned) scanning = true
        } else if (mayBeBlocked && name != null && activity?.shouldShowRequestPermissionRationale(name) == false) {
            // Android did not even show its dialog, so the settings page is the only way left.
            openAppSettings(context)
        }
    }
    fun ask(name: String, again: Boolean) {
        asked = name
        mayBeBlocked = again && activity?.shouldShowRequestPermissionRationale(name) == false
        permission.launch(name)
    }

    var playing by remember { mutableStateOf<String?>(null) }
    fun play(key: String?) {
        playing = key
        if (key == null) RingPlayer.stopPreview() else RingPlayer.preview(context, draft.copy(sound = key))
    }
    LaunchedEffect(playing) {
        if (playing != null) {
            // The player ends a preview by itself after this time.
            delay(12_000)
            playing = null
        }
    }
    LifecycleResumeEffect(Unit) {
        onPauseOrDispose { play(null) }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importing = true
            scope.launch {
                val sound = importSound(context, uri)
                importing = false
                if (sound == null) {
                    messages?.show("این فایل باز نشد. یه آهنگ دیگه (تا ۳۰ مگابایت) انتخاب کن")
                } else {
                    update {
                        it.copy(sound = Sounds.CUSTOM, customSoundFile = sound.file, customSoundName = sound.name)
                    }
                }
            }
        }
    }

    val tried = draft.missions.firstOrNull { it.type == trying }
    when {
        tried != null -> EditorTrial(
            mission = tried,
            onDone = {
                if (trying != null) messages?.show("آفرین! صبح هم همینه")
                trying = null
            },
            onClose = { trying = null },
        )
        scanning -> EditorScan(
            onCode = { code ->
                if (scanning) {
                    scanning = false
                    update { it.withMission(MissionType.BARCODE) { mission -> mission.copy(barcode = code) } }
                    messages?.show("بارکد ثبت شد")
                }
            },
            onFailure = {
                scanning = false
                messages?.show("دوربین باز نشد")
            },
            onClose = { scanning = false },
        )
        else -> {
            fun leave() {
                if (draft == initial) onClose() else leaving = true
            }
            BackHandler { leave() }
            EditorForm(
                isNew = initial.id == 0,
                scroll = scroll,
                ready = !importing,
                onBack = ::leave,
                onTest = {
                    play(null)
                    if (Store.state.value.session?.test == false) {
                        messages?.show("اول زنگِ الان رو تموم کن")
                    } else {
                        Engine.test(context, draft)
                        messages?.show("۱۰ ثانیهٔ دیگه زنگ می‌خوره")
                    }
                },
                onSave = {
                    val id = saveDraft(context, draft)
                    messages?.show(armedMessage(id))
                    onClose()
                },
            ) {
                EditorTimeCard(draft, update)
                EditorDaysCard(draft.days) { days -> update { it.copy(days = days) } }
                EditorCard("اسم زنگ") {
                    OutlinedTextField(
                        value = draft.label,
                        onValueChange = { text -> update { it.copy(label = text.take(40)) } },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("مثلاً: پاشو، کلاس داری") },
                        singleLine = true,
                    )
                }
                EditorMissionsCard(
                    draft = draft,
                    open = openMission,
                    permissionCheck = permissionCheck,
                    onOpen = { openMission = it },
                    update = update,
                    onAdd = { picking = true },
                    onTry = {
                        play(null)
                        trying = it
                    },
                    onScan = { scanning = true },
                    onAllow = { ask(it, again = true) },
                )
                EditorSoundCard(
                    draft = draft,
                    update = update,
                    playing = playing,
                    onPlay = ::play,
                    importing = importing,
                    onPickFile = {
                        play(null)
                        runCatching { filePicker.launch(arrayOf("audio/*")) }
                            .onFailure { messages?.show("برنامه‌ای برای انتخاب فایل پیدا نشد") }
                    },
                )
                EditorSnoozeCard(draft, update)
                EditorEvilCard(draft.evil) { on -> update { it.copy(evil = on) } }
                EditorWakeCheckCard(draft.wakeCheckMinutes) { minutes ->
                    update { it.copy(wakeCheckMinutes = minutes) }
                }
                if (initial.id != 0) {
                    TextButton(
                        onClick = { deleting = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text("حذف زنگ", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }

    if (picking) {
        EditorMissionPicker(
            added = draft.missions.map { it.type },
            onPick = { type ->
                picking = false
                update { it.copy(missions = it.missions + MissionConfig(type)) }
                openMission = type
                val needed = MissionSupport.permission(type)
                when {
                    needed != null && !hasPermission(context, needed) -> ask(needed, again = false)
                    type == MissionType.BARCODE -> scanning = true
                }
            },
            onDismiss = { picking = false },
        )
    }
    if (leaving) {
        ConfirmDialog(
            title = "بدون ذخیره می‌ری؟",
            text = "تغییراتی که دادی از بین می‌ره.",
            confirm = "آره، بی‌خیال",
            dismiss = "می‌مونم",
            onConfirm = onClose,
            onDismiss = { leaving = false },
        )
    }
    if (deleting) {
        ConfirmDialog(
            title = "این زنگ حذف بشه؟",
            text = "دیگه برنمی‌گرده.",
            confirm = "حذف کن",
            dismiss = "نه، باشه",
            onConfirm = {
                Engine.delete(context, initial.id)
                onClose()
            },
            onDismiss = { deleting = false },
        )
    }
}

private fun saveDraft(context: Context, draft: Alarm): Int {
    val custom = draft.sound == Sounds.CUSTOM
    val alarm = draft.copy(
        enabled = true,
        label = draft.label.trim(),
        customSoundFile = draft.customSoundFile.takeIf { custom },
        customSoundName = draft.customSoundName.takeIf { custom },
    )
    val id = Engine.save(context, alarm)
    deleteUnusedSounds()
    return id
}

private fun openAppSettings(context: Context) {
    val page = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    runCatching { context.startActivity(page) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorForm(
    isNew: Boolean,
    scroll: ScrollState,
    /** False while a sound is being copied. */
    ready: Boolean,
    onBack: () -> Unit,
    onTest: () -> Unit,
    onSave: () -> Unit,
    sections: @Composable () -> Unit,
) {
    Scaffold(
        modifier = Modifier.imePadding(),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (isNew) "زنگ جدید" else "ویرایش زنگ",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "برگشت")
                    }
                },
                actions = {
                    TextButton(onClick = onTest, enabled = ready) { Text("آزمایش ۱۰ ثانیه‌ای") }
                },
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Button(
                    onClick = onSave,
                    modifier = Modifier
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    enabled = ready,
                ) { Text("ذخیره") }
            }
        },
        snackbarHost = { MessagesHost() },
    ) { inner ->
        Column(
            Modifier.fillMaxSize().padding(inner).verticalScroll(scroll).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { sections() }
    }
}

@Composable
private fun EditorTrial(mission: MissionConfig, onDone: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val seed = rememberSaveable { System.currentTimeMillis() }
    val config = remember { MissionSupport.orFallback(context, mission) }
    val scope = remember { MissionScope(seed = seed, evil = false, onActivity = { }, onDone = onDone) }
    EditorFullScreen(config.type.title(), onClose) {
        MissionHost(config, scope, Modifier.fillMaxWidth().weight(1f))
    }
}

@Composable
private fun EditorScan(onCode: (String) -> Unit, onFailure: () -> Unit, onClose: () -> Unit) {
    EditorFullScreen("اسکن بارکد", onClose) {
        Text(
            "یه چیزی رو اسکن کن که از تخت دوره؛ مثلاً پشت خمیردندون. صبح باید بری سراغ همون.",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodyLarge,
        )
        BarcodeScanner(onCode, onFailure, Modifier.fillMaxWidth().weight(1f))
    }
}

@Composable
private fun EditorFullScreen(
    title: String,
    onClose: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "بستن") }
            Text(title, style = MaterialTheme.typography.titleLarge)
        }
        content()
    }
}
