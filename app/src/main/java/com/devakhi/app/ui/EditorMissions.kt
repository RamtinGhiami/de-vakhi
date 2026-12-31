package com.devakhi.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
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

private const val MAX_MISSIONS = 4
private val withDifficulty = setOf(MissionType.MATH, MissionType.MEMORY, MissionType.ORDER, MissionType.SHAKE)
private val difficulties = listOf(1 to "آسون", 2 to "متوسط", 3 to "سخت")

@Composable
internal fun EditorMissionsCard(
    draft: Alarm,
    open: MissionType?,
    /** Changes whenever a permission may have changed. */
    permissionCheck: Int,
    onOpen: (MissionType?) -> Unit,
    update: EditorUpdate,
    onAdd: () -> Unit,
    onTry: (MissionType) -> Unit,
    onScan: () -> Unit,
    onAllow: (String) -> Unit,
) {
    val missions = draft.missions
    EditorCard("برای خاموش کردن باید…") {
        if (missions.isEmpty()) EditorHint("فقط با نگه داشتن دکمه خاموش می‌شه.")
        missions.forEachIndexed { index, mission ->
            val type = mission.type
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.medium,
            ) {
                Column(Modifier.fillMaxWidth()) {
                    EditorMissionHead(mission, open == type) { onOpen(if (open == type) null else type) }
                    EditorMissionWarning(mission, permissionCheck, onScan, onAllow)
                    if (open == type) {
                        EditorMissionOptions(
                            mission = mission,
                            canMoveUp = index > 0,
                            canMoveDown = index < missions.lastIndex,
                            onChange = { changed -> update { it.withMission(type) { changed } } },
                            onMove = { by -> update { it.copy(missions = it.missions.swapped(index, index + by)) } },
                            onRemove = { update { a -> a.copy(missions = a.missions.filterNot { it.type == type }) } },
                            onTry = { onTry(type) },
                            onScan = onScan.takeIf { type == MissionType.BARCODE && mission.barcode != null },
                        )
                    }
                }
            }
        }
        if (missions.size < MAX_MISSIONS) {
            OutlinedButton(onClick = onAdd, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                Text("اضافه کردن مأموریت")
            }
        } else {
            EditorHint("بیشتر از ${Fa.num(MAX_MISSIONS)} تا نمی‌شه؛ همین‌ها بسه!")
        }
        if (missions.size > 1) {
            EditorSwitch(
                title = "هر روز یکی شانسی",
                hint = "به جای همه، هر بار فقط یکیشون میاد.",
                checked = draft.randomMission,
                onChange = { on -> update { it.copy(randomMission = on) } },
            )
        }
    }
}

private fun <T> List<T>.swapped(a: Int, b: Int): List<T> =
    if (a !in indices || b !in indices) this else toMutableList().also { it[a] = this[b]; it[b] = this[a] }

@Composable
private fun EditorMissionHead(mission: MissionConfig, open: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = if (open) "بستن" else "تنظیم", role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(mission.type.iconRes()),
            contentDescription = null,
            modifier = Modifier.size(28.dp),
            tint = MaterialTheme.colorScheme.secondary,
        )
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(mission.type.title(), style = MaterialTheme.typography.titleMedium)
            EditorHint(mission.summary())
        }
        Icon(
            if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            contentDescription = null,
        )
    }
}

/** Says what is missing for this mission. Unless it can do without, math will take its place. */
@Composable
private fun EditorMissionWarning(
    mission: MissionConfig,
    permissionCheck: Int,
    onScan: () -> Unit,
    onAllow: (String) -> Unit,
) {
    val context = LocalContext.current
    val hardware = remember(mission.type) { MissionSupport.hasHardware(context, mission.type) }
    val refused = remember(mission.type, permissionCheck) {
        MissionSupport.permission(mission.type)?.takeIf { !hasPermission(context, it) }
    }
    val unscanned = mission.type == MissionType.BARCODE && mission.barcode == null
    if (hardware && refused == null && !unscanned) return
    // Steps are also counted without the permission, by the movement of the phone.
    val works = refused != null && MissionSupport.isUsable(context, mission)
    val color = if (works) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (works) Icons.Default.Info else Icons.Default.Warning,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = color,
            )
            Text(
                when {
                    !hardware -> "گوشیت حسگرش رو نداره؛ جاش پازل ریاضی میاد."
                    works -> "بدون اجازه هم کار می‌کنه، ولی با اجازه دقیق‌تر می‌شماره."
                    refused != null -> "اجازه‌ش رو ندادی؛ تا ندی، جاش پازل ریاضی میاد."
                    else -> "هنوز چیزی اسکن نکردی؛ تا نکنی، جاش پازل ریاضی میاد."
                },
                Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = color,
            )
        }
        when {
            !hardware -> Unit
            refused != null -> TextButton(onClick = { onAllow(refused) }) { Text("اجازه می‌دم") }
            else -> TextButton(onClick = onScan) { Text("اسکن کن") }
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
    /** Not null when there is a registered code that can be replaced. */
    onScan: (() -> Unit)?,
) {
    val type = mission.type
    val range = type.countRange
    Column(
        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (type in withDifficulty) {
            EditorChoices(difficulties, mission.difficulty) { onChange(mission.copy(difficulty = it)) }
        }
        if (range.first < range.last) {
            EditorSlider(
                title = "چند تا؟",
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
            if (onScan != null) TextButton(onClick = onScan) { Text("اسکن دوباره") }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditorMissionPicker(added: List<MissionType>, onPick: (MissionType) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Text(
                "با چی بیدارت کنم؟",
                Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                style = MaterialTheme.typography.titleLarge,
            )
            MissionType.entries.forEach { type ->
                val hardware = remember(type) { MissionSupport.hasHardware(context, type) }
                EditorPickerRow(
                    type = type,
                    // A session runs every type at most once, so a second one would never show up.
                    obstacle = when {
                        type in added -> "همین الان توی لیسته"
                        !hardware -> "گوشیت حسگرش رو نداره"
                        else -> null
                    },
                    onClick = { onPick(type) },
                )
            }
        }
    }
}

@Composable
private fun EditorPickerRow(type: MissionType, obstacle: String?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = obstacle == null, role = Role.Button, onClick = onClick)
            .alpha(if (obstacle == null) 1f else 0.55f)
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(type.iconRes()),
            contentDescription = null,
            modifier = Modifier.size(32.dp),
            tint = MaterialTheme.colorScheme.secondary,
        )
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(type.title(), style = MaterialTheme.typography.titleMedium)
            EditorHint(obstacle ?: type.explanation())
        }
    }
}
