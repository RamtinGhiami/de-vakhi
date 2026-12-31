package com.devakhi.app.ui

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
private val difficulties = listOf(1 to "آسون", 2 to "متوسط", 3 to "سخت")
private val mathDifficulties = listOf(1 to "آسون", 2 to "متوسط", 3 to "افسانه‌ای")

/** Missions that need something registered beforehand. */
internal val MissionConfig.unregistered: Boolean
    get() = (type == MissionType.BARCODE && barcode == null) || (type == MissionType.PHOTO && photo == null)

private val MissionType.registers: Boolean
    get() = this == MissionType.BARCODE || this == MissionType.PHOTO

@Composable
internal fun missionsSummary(alarm: Alarm, permissionCheck: Int): String {
    if (alarm.missions.isEmpty()) return "فقط نگه داشتن دکمه"
    val context = LocalContext.current
    val broken = remember(alarm.missions, permissionCheck) {
        alarm.missions.any { !MissionSupport.isUsable(context, it) }
    }
    val names = alarm.missions.joinToString("، ") { it.type.title() }
    val random = if (alarm.randomMission && alarm.missions.size > 1) "یکی شانسی: " else ""
    return random + names + if (broken) " · یه چیزی کم داره!" else ""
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
    if (missions.isEmpty()) EditorHint("فقط با نگه داشتن دکمه خاموش می‌شه.")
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
                "بعدش اسکن بارکد هم بذار",
                summary = "قدم‌ها رو توی تخت هم می‌شه تقلب کرد؛ بارکدِ توی دستشویی رو نه.",
                icon = painterResource(MissionType.BARCODE.iconRes()),
                onClick = { onPick(MissionType.BARCODE) },
                trailing = { Icon(Icons.Default.Add, contentDescription = null) },
            )
        }
    }
    if (missions.size < MAX_MISSIONS) {
        SecondaryButton(
            "اضافه کردن مأموریت",
            onAdd,
            Modifier.fillMaxWidth(),
            icon = rememberVectorPainter(Icons.Default.Add),
        )
    } else {
        EditorHint("بیشتر از ${Fa.num(MAX_MISSIONS)} تا نمی‌شه؛ همین‌ها بسه!")
    }
    if (missions.size > 1) {
        SwitchRow(
            "هر روز یکی شانسی",
            summary = "به جای همه، هر بار فقط یکیشون میاد.",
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
            !hardware -> "گوشیت حسگرش رو نداره؛ جاش پازل ریاضی میاد."
            works -> "بدون اجازه هم کار می‌کنه، ولی با اجازه دقیق‌تر می‌شماره."
            refused != null -> "اجازه‌ش رو ندادی؛ تا ندی، جاش پازل ریاضی میاد."
            mission.type == MissionType.PHOTO -> "هنوز عکسی ثبت نکردی؛ تا نکنی، جاش پازل ریاضی میاد."
            else -> "هنوز چیزی اسکن نکردی؛ تا نکنی، جاش پازل ریاضی میاد."
        },
        style = MaterialTheme.typography.bodyMedium,
        color = if (works) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
    )
    when {
        !hardware -> Unit
        refused != null -> TextButton(onClick = { onAllow(refused) }) { Text("اجازه می‌دم") }
        else -> TextButton(onClick = { onRegister(mission.type) }) {
            Text(if (mission.type == MissionType.PHOTO) "عکس بگیر" else "اسکن کن")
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
                "افسانه‌ای واقعاً سخته؛ اول امتحانش کن، وگرنه صبح نیم ساعت زنگ می‌خوره.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
    if (range.first < range.last) {
        SunSlider(
            title = if (type == MissionType.LIGHT) "چند ثانیه؟" else "چند تا؟",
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
        TextButton(onClick = onTry) { Text("همین حالا امتحان کن") }
        if (onRegister != null) {
            TextButton(onClick = onRegister) {
                Text(if (type == MissionType.PHOTO) "عکس دوباره" else "اسکن دوباره")
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (canMoveUp) {
                IconButton(onClick = { onMove(-1) }) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "بردن به بالا")
                }
            }
            if (canMoveDown) {
                IconButton(onClick = { onMove(1) }) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "بردن به پایین")
                }
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Delete, contentDescription = "برداشتن ${type.title()}")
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
            type in added -> "همین الان توی لیسته"
            !hardware -> "گوشیت حسگرش رو نداره"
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
