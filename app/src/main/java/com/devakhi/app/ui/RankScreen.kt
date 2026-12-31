package com.devakhi.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import com.devakhi.app.BuildConfig
import com.devakhi.app.core.AppState
import com.devakhi.app.core.Board
import com.devakhi.app.core.Community
import com.devakhi.app.core.Fa
import com.devakhi.app.core.Player
import com.devakhi.app.core.Profile
import com.devakhi.app.core.Store
import com.devakhi.app.core.Xp
import com.devakhi.app.ui.design.EmptyState
import com.devakhi.app.ui.design.GlassCard
import com.devakhi.app.ui.design.PrimaryButton
import com.devakhi.app.ui.design.SectionCard
import com.devakhi.app.ui.design.SunSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val community = Community(BuildConfig.SERVER)

private val avatarColors = listOf(
    0xFF4C6A92, 0xFF4F7F73, 0xFF7A6A9A, 0xFF8A6D54, 0xFF5E7C4A, 0xFF8C5F6B,
).map { Color(it) }

@Composable
private fun Avatar(name: String, avatar: Int) {
    Box(
        Modifier.size(40.dp).background(avatarColors[avatar.mod(avatarColors.size)], CircleShape),
        contentAlignment = Alignment.Center,
    ) { Text(name.take(1), color = Color.White, style = MaterialTheme.typography.titleMedium) }
}

@Composable
fun RankScreen(state: AppState) {
    val player = state.player
    val scope = rememberCoroutineScope()
    var board by remember { mutableStateOf<Board?>(null) }
    var failed by remember { mutableStateOf(false) }
    var round by remember { mutableIntStateOf(0) }
    var open by remember { mutableStateOf<Profile?>(null) }
    var leaving by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(player?.id, state.history.size, round) {
        if (player == null) return@LaunchedEffect
        failed = false
        val fresh = withContext(Dispatchers.IO) {
            community.send(player.token, Community.thisWeek(state.history, System.currentTimeMillis()))
            community.board(player.token)
        }
        if (fresh != null) board = fresh else failed = true
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { Text("رتبهٔ این هفته", style = MaterialTheme.typography.headlineSmall) }
        if (player == null) {
            item { JoinCard() }
            return@LazyColumn
        }
        if (failed) {
            item {
                EmptyState(
                    "به سرور وصل نشدیم",
                    "اینترنت رو نگاه کن و دوباره امتحان کن.",
                    actionText = "دوباره",
                    onAction = { round++ },
                )
            }
        }
        board?.let { shown ->
            item {
                GlassCard(highlight = true) {
                    Text(
                        shown.me?.let { "تو رتبهٔ ${Fa.num(it.rank)} هستی" } ?: "این هفته هنوز امتیازی نداری",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text("امتیاز این هفته: ${Fa.num(shown.me?.score ?: 0)}. هفته از شنبه شروع می‌شه.")
                }
            }
            items(shown.top, key = { it.id }) { row ->
                GlassCard(
                    highlight = row.id == player.id,
                    onClick = { scope.launch { open = withContext(Dispatchers.IO) { community.profile(row.id) } } },
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(Fa.num(shown.top.indexOf(row) + 1), style = MaterialTheme.typography.titleLarge)
                        Avatar(row.nickname, row.avatar)
                        Text(row.nickname, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Text(Fa.num(row.score), color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        item { TextButton(onClick = { leaving = true }) { Text("خروج از رتبه‌بندی و پاک کردن پروفایل") } }
    }

    open?.let { profile ->
        SunSheet({ open = null }, profile.nickname) {
            Text("سطح ${Fa.num(Xp.level(profile.xp))}، ${Fa.num(profile.xp)} امتیاز")
            Text("امتیاز این هفته: ${Fa.num(profile.weekScore)}")
            Text("بهترین هفته: ${Fa.num(profile.bestWeek)}")
            Text("دفعه‌هایی که بیدار شده: ${Fa.num(profile.wakes)}")
        }
    }

    if (leaving && player != null) {
        ConfirmDialog(
            title = "پروفایلت پاک بشه؟",
            text = "اسم و امتیازهات از سرور پاک می‌شن و برنمی‌گردن. امتیاز داخل گوشی می‌مونه.",
            confirm = "پاک کن",
            dismiss = "نه، باشه",
            onConfirm = {
                leaving = false
                scope.launch {
                    if (withContext(Dispatchers.IO) { community.leave(player.token) }) {
                        Store.update { it.copy(player = null) }
                        board = null
                    } else {
                        failed = true
                    }
                }
            },
            onDismiss = { leaving = false },
        )
    }
}

@Composable
private fun JoinCard() {
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    SectionCard(
        "عضویت",
        summary = "فقط یه اسم مستعار لازمه. اسم، امتیاز و ساعت بیدار شدن‌های این هفته به سرور فرستاده می‌شه؛ " +
            "اسم و امتیازت رو بقیه هم می‌بینن.",
    ) {
        OutlinedTextField(
            name,
            { name = it.take(20) },
            Modifier.fillMaxWidth(),
            label = { Text("اسم مستعار") },
            singleLine = true,
        )
        if (failed) {
            Text("نشد. اسم باید ۲ تا ۲۰ حرف باشه و اینترنت وصل باشه.", color = MaterialTheme.colorScheme.error)
        }
        PrimaryButton(
            "عضو می‌شم",
            onClick = {
                busy = true
                failed = false
                scope.launch {
                    val joined: Player? = withContext(Dispatchers.IO) {
                        community.join(name, name.hashCode().mod(avatarColors.size))
                    }
                    busy = false
                    if (joined == null) failed = true else Store.update { it.copy(player = joined) }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy && name.trim().length >= 2,
        )
    }
}
