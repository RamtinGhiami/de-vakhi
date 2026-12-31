package com.devakhi.app.ui

import com.devakhi.app.core.localText

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.Fa
import com.devakhi.app.core.MissionConfig
import com.devakhi.app.core.MissionType
import com.devakhi.app.core.countRange
import com.devakhi.app.missions.MissionSupport
import com.devakhi.app.missions.explanation
import com.devakhi.app.missions.iconRes
import com.devakhi.app.missions.summary
import com.devakhi.app.missions.title
import com.devakhi.app.ui.design.ChoiceChips
import com.devakhi.app.ui.design.GlassCard
import com.devakhi.app.ui.design.SecondaryButton
import com.devakhi.app.ui.design.SettingRow
import com.devakhi.app.ui.design.SunSlider
import com.devakhi.app.ui.design.SwitchRow

private const val MAX_MISSIONS = 4
private val withDifficulty =
    setOf(MissionType.MATH, MissionType.MEMORY, MissionType.ORDER, MissionType.SHAKE, MissionType.SEQUENCE)
private val difficulties get() = listOf(1 to localText("آسون", "Easy"), 2 to localText("متوسط", "Medium"), 3 to localText("سخت", "Hard"))
private val mathDifficulties get() = listOf(1 to localText("آسون", "Easy"), 2 to localText("متوسط", "Medium"), 3 to localText("افسانه‌ای", "Legendary"))

/** Missions that need something registered beforehand. */
internal val MissionConfig.unregistered: Boolean
    get() = (type == MissionType.BARCODE && barcode == null) || (type == MissionType.PHOTO && photo == null)

private val MissionType.registers: Boolean
    get() = this == MissionType.BARCODE || this == MissionType.PHOTO

@Composable
internal fun missionsSummary(alarm: Alarm, permissionCheck: Int): String {
    if (alarm.missions.isEmpty()) return localText("فقط نگه داشتن دکمه", "Hold to stop")
    val context = LocalContext.current
    val broken = remember(alarm.missions, permissionCheck) {
        alarm.missions.any { !MissionSupport.isUsable(context, it) }
    }
    val names = alarm.missions.joinToString("، ") { it.type.title() }
    val random = if (alarm.randomMission && alarm.missions.size > 1) localText("یکی شانسی: ", "Random: ") else ""
    return random + names + if (broken) localText(" · یه چیزی کم داره!", " · Setup required") else ""
}

@Composable
internal fun EditorMissionsContent(
    draft: Alarm,
    open: MissionType?,
    /** Changes whenever a permission may have changed. */
    permissionCheck: Int,
    onOpen: (MissionType?) -> Unit,
    update: EditorUpdate,
    onAdd: () -> Unit,
    onPick: (MissionType) -> Unit,
    onTry: (MissionType) -> Unit,
    onRegister: (MissionType) -> Unit,
    onAllow: (String) -> Unit,
) {
    val missions = draft.missions
    if (missions.isEmpty()) EditorHint(localText("فقط با نگه داشتن دکمه خاموش می‌شه.", "Hold the button to stop the alarm."))
    missions.forEachIndexed { index, mission ->
        val type = mission.type
        GlassCard(highlight = open == type) {
            SettingRow(
                type.title(),
                summary = mission.summary(),
                icon = painterResource(type.iconRes()),
                onClick = { onOpen(if (open == type) null else type) },
                trailing = {
                    Icon(
                        if (open == type) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                    )
                },
            )
            EditorMissionWarning(mission, permissionCheck, onRegister, onAllow)
            if (open == type) {
                EditorMissionOptions(
                    mission = mission,
                    canMoveUp = index > 0,
                    canMoveDown = index < missions.lastIndex,
                    onChange = { changed -> update { it.withMission(type) { changed } } },
                    onMove = { by -> update { it.copy(missions = it.missions.swapped(index, index + by)) } },
                    onRemove = { update { a -> a.copy(missions = a.missions.filterNot { it.type == type }) } },
                    onTry = { onTry(type) },
                    onRegister = { onRegister(type) }.takeIf { type.registers && !mission.unregistered },
                )
            }
        }
    }
    val types = missions.map { it.type }
    if (MissionType.STEPS in types && MissionType.BARCODE !in types && missions.size < MAX_MISSIONS) {
        val context = LocalContext.current
        if (remember { MissionSupport.hasHardware(context, MissionType.BARCODE) }) {
            SettingRow(
                localText("بعدش اسکن بارکد هم بذار", "Add barcode verification"),
                summary = localText("قدم‌ها رو توی تخت هم می‌شه تقلب کرد؛ بارکدِ توی دستشویی رو نه.", "Scan a code away from bed to confirm your steps."),
                icon = painterResource(MissionType.BARCODE.iconRes()),
                onClick = { onPick(MissionType.BARCODE) },
                trailing = { Icon(Icons.Default.Add, contentDescription = null) },
            )
        }
    }
    if (missions.size < MAX_MISSIONS) {
        SecondaryButton(
            localText("اضافه کردن مأموریت", "Add mission"),
            onAdd,
            Modifier.fillMaxWidth(),
            icon = rememberVectorPainter(Icons.Default.Add),
        )
    } else {
        EditorHint(localText("بیشتر از ${Fa.num(MAX_MISSIONS)} تا نمی‌شه؛ همین‌ها بسه!", "Limit: ${Fa.num(MAX_MISSIONS)} missions"))
    }
    if (missions.size > 1) {
        SwitchRow(
            localText("هر روز یکی شانسی", "Random mission"),
            summary = localText("به جای همه، هر بار فقط یکیشون میاد.", "Pick one mission at random each time."),
            checked = draft.randomMission,
            onCheckedChange = { on -> update { it.copy(randomMission = on) } },
        )
    }
}

private fun <T> List<T>.swapped(a: Int, b: Int): List<T> =
    if (a !in indices || b !in indices) this else toMutableList().also { it[a] = this[b]; it[b] = this[a] }

/** Says what is missing for this mission. Unless it can do without, math will take its place. */
@Composable
private fun EditorMissionWarning(
    mission: MissionConfig,
    permissionCheck: Int,
    onRegister: (MissionType) -> Unit,
    onAllow: (String) -> Unit,
) {
    val context = LocalContext.current
    val hardware = remember(mission.type) { MissionSupport.hasHardware(context, mission.type) }
    val refused = remember(mission.type, permissionCheck) {
        MissionSupport.permission(mission.type)?.takeIf { !hasPermission(context, it) }
    }
    if (hardware && refused == null && !mission.unregistered) return
    // Steps are also counted without the permission, by the movement of the phone.
    val works = refused != null && MissionSupport.isUsable(context, mission)
    Text(
        when {
            !hardware -> localText("گوشیت حسگرش رو نداره؛ جاش پازل ریاضی میاد.", "Sensor unavailable. A math puzzle will be used.")
            works -> localText("بدون اجازه هم کار می‌کنه، ولی با اجازه دقیق‌تر می‌شماره.", "Permission improves accuracy.")
            refused != null -> localText("اجازه‌ش رو ندادی؛ تا ندی، جاش پازل ریاضی میاد.", "Grant permission to use this instead of math.")
            mission.type == MissionType.PHOTO -> localText("هنوز عکسی ثبت نکردی؛ تا نکنی، جاش پازل ریاضی میاد.", "Save a reference photo or math will be used.")
            else -> localText("هنوز چیزی اسکن نکردی؛ تا نکنی، جاش پازل ریاضی میاد.", "Save a barcode or math will be used.")
        },
        style = MaterialTheme.typography.bodyMedium,
        color = if (works) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
    )
    when {
        !hardware -> Unit
        refused != null -> TextButton(onClick = { onAllow(refused) }) { Text(localText("اجازه می‌دم", "Allow")) }
        else -> TextButton(onClick = { onRegister(mission.type) }) {
            Text(if (mission.type == MissionType.PHOTO) localText("عکس بگیر", "Take photo") else localText("اسکن کن", "Scan"))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorMissionOptions(
    mission: MissionConfig,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onChange: (MissionConfig) -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
    onTry: () -> Unit,
    /** Not null when there is a registered code or photo that can be replaced. */
    onRegister: (() -> Unit)?,
) {
    val type = mission.type
    val range = type.countRange
    if (type in withDifficulty) {
        ChoiceChips(
            if (type == MissionType.MATH) mathDifficulties else difficulties,
            mission.difficulty,
            { onChange(mission.copy(difficulty = it)) },
        )
        if (type == MissionType.MATH && mission.difficulty >= 3) {
            Text(
                localText("افسانه‌ای واقعاً سخته؛ اول امتحانش کن، وگرنه صبح نیم ساعت زنگ می‌خوره.", "Try Legendary before using it for an alarm."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
    if (range.first < range.last) {
        SunSlider(
            title = if (type == MissionType.LIGHT) localText("چند ثانیه؟", "Seconds") else localText("چند تا؟", "Count"),
            valueText = Fa.num(mission.count),
            value = mission.count,
            range = range,
            step = when (type) {
                MissionType.STEPS -> 5
                MissionType.SHAKE -> 10
                else -> 1
            },
            onChange = { onChange(mission.copy(count = it)) },
        )
    }
    FlowRow(verticalArrangement = Arrangement.Center) {
        TextButton(onClick = onTry) { Text(localText("همین حالا امتحان کن", "Try now")) }
        if (onRegister != null) {
            TextButton(onClick = onRegister) {
                Text(if (type == MissionType.PHOTO) localText("عکس دوباره", "Retake") else localText("اسکن دوباره", "Rescan"))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (canMoveUp) {
                IconButton(onClick = { onMove(-1) }) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = localText("بردن به بالا", "Move up"))
                }
            }
            if (canMoveDown) {
                IconButton(onClick = { onMove(1) }) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = localText("بردن به پایین", "Move down"))
                }
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Delete, contentDescription = localText("برداشتن ${type.title()}", "Remove ${type.title()}"))
            }
        }
    }
}

@Composable
internal fun EditorMissionPicker(added: List<MissionType>, onPick: (MissionType) -> Unit) {
    val context = LocalContext.current
    MissionType.entries.forEach { type ->
        val hardware = remember(type) { MissionSupport.hasHardware(context, type) }
        // A session runs every type at most once, so a second one would never show up.
        val obstacle = when {
            type in added -> localText("همین الان توی لیسته", "Already added")
            !hardware -> localText("گوشیت حسگرش رو نداره", "Sensor unavailable")
            else -> null
        }
        SettingRow(
            type.title(),
            summary = obstacle ?: type.explanation(),
            icon = painterResource(type.iconRes()),
            enabled = obstacle == null,
            onClick = { onPick(type) },
        )
    }
}
