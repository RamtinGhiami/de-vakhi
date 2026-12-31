package com.devakhi.app.ui

import com.devakhi.app.core.localText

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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.MissionConfig
import com.devakhi.app.core.MissionType
import com.devakhi.app.core.NextRing
import com.devakhi.app.core.Sounds
import com.devakhi.app.core.Store
import com.devakhi.app.engine.Engine
import com.devakhi.app.engine.RingPlayer
import com.devakhi.app.missions.BarcodeScanner
import com.devakhi.app.missions.MissionHost
import com.devakhi.app.missions.MissionScope
import com.devakhi.app.missions.MissionSupport
import com.devakhi.app.missions.PhotoCapture
import com.devakhi.app.missions.title
import com.devakhi.app.ui.design.PrimaryButton
import com.devakhi.app.ui.design.SectionCard
import com.devakhi.app.ui.design.SettingRow
import com.devakhi.app.ui.design.SunSheet
import com.devakhi.app.ui.design.SunriseBackground
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZoneId

/** A change to the draft. Sections send changes, not whole alarms, so that two at once both count. */
internal typealias EditorUpdate = ((Alarm) -> Alarm) -> Unit

private enum class EditorSection(private val label: () -> String) {
    DAYS({ localText("کِی زنگ بزنه؟", "Schedule") }),
    MISSIONS({ localText("برای خاموش کردن باید…", "To stop the alarm…") }),
    SOUND({ localText("صدا", "Sound") }),
    SNOOZE({ localText("چرت", "Snooze") }),
    EXTRAS({ localText("بیشتر", "More") });
    val title get() = label()
}

@Composable
fun EditorScreen(initial: Alarm, onClose: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val messages = LocalMessages.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()

    var draft by rememberSaveable(stateSaver = AlarmSaver) { mutableStateOf(initial) }
    val update: EditorUpdate = { change -> draft = change(draft) }
    var section by rememberSaveable { mutableStateOf<EditorSection?>(null) }
    var openMission by rememberSaveable { mutableStateOf<MissionType?>(null) }
    var trying by rememberSaveable { mutableStateOf<MissionType?>(null) }
    var registering by rememberSaveable { mutableStateOf<MissionType?>(null) }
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
            if (name == Manifest.permission.CAMERA) {
                registering = draft.missions.firstOrNull { it.unregistered }?.type
            }
        } else if (mayBeBlocked && name != null && activity?.shouldShowRequestPermissionRationale(name) == false) {
            // Android did not even show its dialog, so the settings page is the only way left.
            openAppSettings(context)
        }
    }
    var disclosure by rememberSaveable { mutableStateOf<String?>(null) }
    var repeatRequest by rememberSaveable { mutableStateOf(false) }
    fun ask(name: String, again: Boolean) {
        disclosure = name
        repeatRequest = again
    }
    fun requestPermission(name: String, again: Boolean) {
        asked = name
        mayBeBlocked = again && activity?.shouldShowRequestPermissionRationale(name) == false
        permission.launch(name)
    }
    disclosure?.let { name ->
        val camera = name == Manifest.permission.CAMERA
        ConfirmDialog(
            title = if (camera) localText("استفاده از دوربین", "Camera access") else localText("شمارش قدم", "Step detection"),
            text = if (camera) localText(
                "برای اسکن بارکد، تطبیق عکس یا شمارش حرکت، تصویر روی دستگاه پردازش می‌شود. عکس مرجع و بارکد ذخیره می‌شوند. ویدیو ذخیره نمی‌شود. ML Kit ممکن است اطلاعات فنی و آمار استفاده را برای Google بفرستد.",
                "Camera missions process images on your device. Reference photos and barcodes are saved. No video is stored. ML Kit may send diagnostics and usage metrics to Google.",
            ) else localText("برای شمارش قدم‌های مأموریت از حسگر فعالیت بدنی استفاده می‌شود. دادهٔ حسگر به سرور ارسال نمی‌شود.", "Physical activity access counts steps during the mission. Sensor data stays local."),
            confirm = localText("ادامه", "Continue"),
            dismiss = localText("فعلاً نه", "Not now"),
            onConfirm = { disclosure = null; requestPermission(name, repeatRequest) },
            onDismiss = { disclosure = null },
        )
    }
    fun add(type: MissionType) {
        picking = false
        update { it.copy(missions = it.missions + MissionConfig(type)) }
        openMission = type
        val needed = MissionSupport.permission(type)
        when {
            needed != null && !hasPermission(context, needed) -> ask(needed, again = false)
            MissionConfig(type).unregistered -> registering = type
        }
    }
    fun register(type: MissionType) {
        val needed = MissionSupport.permission(type)
        if (needed != null && !hasPermission(context, needed)) ask(needed, again = true) else registering = type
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
    fun acceptSound(uri: android.net.Uri?) {
        if (uri != null) {
            importing = true
            scope.launch {
                val sound = importSound(context, uri)
                importing = false
                if (sound == null) {
                    messages?.show(localText("این فایل باز نشد. یه آهنگ دیگه (تا ۳۰ مگابایت) انتخاب کن", "Choose another audio file under 30 MB."))
                } else {
                    update {
                        it.copy(sound = Sounds.CUSTOM, customSoundFile = sound.file, customSoundName = sound.name)
                    }
                }
            }
        }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { acceptSound(it) }
    val recorder = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) acceptSound(result.data?.data)
    }
    fun registered(type: MissionType, message: String, change: (MissionConfig) -> MissionConfig) {
        // The camera may report more than once.
        if (registering != type) return
        registering = null
        update { it.withMission(type, change) }
        messages?.show(message)
    }
    fun cameraFailed() {
        registering = null
        messages?.show(localText("دوربین باز نشد", "Camera unavailable"))
    }

    val tried = draft.missions.firstOrNull { it.type == trying }
    when {
        tried != null -> EditorTrial(
            mission = tried,
            onDone = {
                if (trying != null) messages?.show(localText("آفرین! صبح هم همینه", "Mission complete"))
                trying = null
            },
            onClose = { trying = null },
        )
        registering == MissionType.BARCODE -> EditorFullScreen(localText("اسکن بارکد", "Scan barcode"), { registering = null }) {
            EditorRegisterHint(localText("یه چیزی رو اسکن کن که از تخت دوره؛ مثلاً پشت خمیردندون. صبح باید بری سراغ همون.", "Scan something away from bed, like your toothpaste."))
            BarcodeScanner(
                { code -> registered(MissionType.BARCODE, localText("بارکد ثبت شد", "Barcode saved")) { it.copy(barcode = code) } },
                ::cameraFailed,
                Modifier.fillMaxWidth().weight(1f),
            )
        }
        registering == MissionType.PHOTO -> EditorFullScreen(localText("عکس از جای مشخص", "Match a photo"), { registering = null }) {
            EditorRegisterHint(localText("از یه جایی دور از تخت عکس بگیر؛ مثلاً روشویی. صبح باید از همون‌جا عکس بگیری.", "Photograph a place away from bed. Match it in the morning."))
            PhotoCapture(
                { file: String -> registered(MissionType.PHOTO, localText("عکس ثبت شد", "Photo saved")) { it.copy(photo = file) } },
                ::cameraFailed,
                Modifier.fillMaxWidth().weight(1f),
            )
        }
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
                        messages?.show(localText("اول زنگِ الان رو تموم کن", "Finish the current alarm first"))
                    } else {
                        Engine.test(context, draft)
                        messages?.show(localText("۱۰ ثانیهٔ دیگه زنگ می‌خوره", "Alarm in 10 seconds"))
                    }
                },
                onSave = {
                    val now = System.currentTimeMillis()
                    val zone = ZoneId.systemDefault()
                    if (NextRing.of(draft.copy(enabled = true, skipUntil = 0), now, zone) == null) {
                        messages?.show(localText("این تاریخ و ساعت گذشته؛ عوضش کن", "Choose a future date and time"))
                    } else {
                        val id = saveDraft(context, draft)
                        messages?.show(armedMessage(id))
                        onClose()
                    }
                },
            ) {
                EditorTimeCard(draft, update)
                SectionCard(title = null) {
                    EditorRow(localText("روزها", "Days"), daysSummary(draft)) { section = EditorSection.DAYS }
                    EditorRow(localText("مأموریت‌ها", "Missions"), missionsSummary(draft, permissionCheck)) {
                        section = EditorSection.MISSIONS
                    }
                    EditorRow(localText("صدا", "Sound"), soundSummary(draft)) { section = EditorSection.SOUND }
                    EditorRow(localText("چرت", "Snooze"), snoozeSummary(draft)) { section = EditorSection.SNOOZE }
                    EditorRow(localText("بیشتر", "More"), extrasSummary(draft)) { section = EditorSection.EXTRAS }
                }
                if (initial.id != 0) {
                    TextButton(
                        onClick = { deleting = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(localText("حذف زنگ", "Delete alarm"), color = MaterialTheme.colorScheme.error) }
                }
            }
            section?.let { open ->
                fun close() {
                    play(null)
                    picking = false
                    section = null
                }
                SunSheet(::close, if (picking) localText("با چی بیدارت کنم؟", "Choose a mission") else open.title) {
                    when (open) {
                        EditorSection.DAYS -> EditorDaysContent(draft, update)
                        EditorSection.MISSIONS -> if (picking) {
                            EditorMissionPicker(draft.missions.map { it.type }, ::add)
                            TextButton(onClick = { picking = false }) { Text(localText("برگشت", "Back")) }
                        } else {
                            EditorMissionsContent(
                                draft = draft,
                                open = openMission,
                                permissionCheck = permissionCheck,
                                onOpen = { openMission = it },
                                update = update,
                                onAdd = { picking = true },
                                onPick = ::add,
                                onTry = {
                                    play(null)
                                    trying = it
                                },
                                onRegister = ::register,
                                onAllow = { ask(it, again = true) },
                            )
                        }
                        EditorSection.SOUND -> EditorSoundContent(
                            draft = draft,
                            update = update,
                            playing = playing,
                            onPlay = ::play,
                            importing = importing,
                            onRecord = {
                                play(null)
                                runCatching {
                                    recorder.launch(android.content.Intent(android.provider.MediaStore.Audio.Media.RECORD_SOUND_ACTION))
                                }.onFailure { messages?.show(localText("ضبط‌کننده‌ای پیدا نشد. یک فایل صوتی انتخاب کنید.", "No recorder found. Select an audio file.")) }
                            },
                            onPickFile = {
                                play(null)
                                runCatching { filePicker.launch(arrayOf("audio/*")) }
                                    .onFailure { messages?.show(localText("برنامه‌ای برای انتخاب فایل پیدا نشد", "No file picker found")) }
                            },
                        )
                        EditorSection.SNOOZE -> EditorSnoozeContent(draft, update)
                        EditorSection.EXTRAS -> EditorExtrasContent(draft, update)
                    }
                    PrimaryButton(localText("باشه", "Done"), ::close, Modifier.fillMaxWidth())
                }
            }
        }
    }

    if (leaving) {
        ConfirmDialog(
            title = localText("بدون ذخیره می‌ری؟", "Discard changes?"),
            text = localText("تغییراتی که دادی از بین می‌ره.", "Your changes will be lost."),
            confirm = localText("آره، بی‌خیال", "Discard"),
            dismiss = localText("می‌مونم", "Stay"),
            onConfirm = onClose,
            onDismiss = { leaving = false },
        )
    }
    if (deleting) {
        ConfirmDialog(
            title = localText("این زنگ حذف بشه؟", "Delete alarm?"),
            text = localText("دیگه برنمی‌گرده.", "This cannot be undone."),
            confirm = localText("حذف کن", "Delete"),
            dismiss = localText("نه، باشه", "Cancel"),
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
        message = draft.message.trim(),
        date = draft.date.takeIf { draft.days.isEmpty() },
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

@Composable
private fun EditorRow(title: String, summary: String, onClick: () -> Unit) {
    SettingRow(title, summary = summary, onClick = onClick)
}

@Composable
private fun EditorRegisterHint(text: String) {
    Text(
        text,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodyLarge,
    )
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
    SunriseBackground(progress = 0f) {
        Scaffold(
            modifier = Modifier.imePadding(),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            if (isNew) localText("زنگ جدید", "New alarm") else localText("ویرایش زنگ", "Edit alarm"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = localText("برگشت", "Back"))
                        }
                    },
                    actions = {
                        TextButton(onClick = onTest, enabled = ready) { Text(localText("آزمایش ۱۰ ثانیه‌ای", "10-second test")) }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent,
                    ),
                )
            },
            bottomBar = {
                PrimaryButton(
                    localText("ذخیره", "Save"),
                    onSave,
                    Modifier
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .fillMaxWidth(),
                    enabled = ready,
                )
            },
            snackbarHost = { MessagesHost() },
        ) { inner ->
            Column(
                Modifier.fillMaxSize().padding(inner).verticalScroll(scroll).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) { sections() }
        }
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
private fun EditorFullScreen(
    title: String,
    onClose: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(onBack = onClose)
    SunriseBackground(progress = 0f) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = localText("بستن", "Close")) }
                Text(title, style = MaterialTheme.typography.titleLarge)
            }
            content()
        }
    }
}
