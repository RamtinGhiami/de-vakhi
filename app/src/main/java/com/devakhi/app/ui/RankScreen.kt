package com.devakhi.app.ui

import com.devakhi.app.core.localText

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
    var board by remember(player?.id) { mutableStateOf<Board?>(null) }
    var failed by remember { mutableStateOf(false) }
    var round by remember { mutableIntStateOf(0) }
    var open by remember { mutableStateOf<Profile?>(null) }
    var leaving by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(player?.id, state.history, round) {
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
        item { Text(localText("رتبهٔ این هفته", "Weekly leaderboard"), style = MaterialTheme.typography.headlineSmall) }
        if (player == null) {
            item { JoinCard() }
            return@LazyColumn
        }
        if (failed) {
            item {
                EmptyState(
                    localText("ارتباط با سرور برقرار نشد", "Server unavailable"),
                    localText("اتصال اینترنت را بررسی کنید.", "Check your internet connection."),
                    actionText = localText("دوباره", "Retry"),
                    onAction = { round++ },
                )
            }
        }
        item {
            TextButton(onClick = { round++ }) { Text(localText("به‌روزرسانی جدول", "Refresh leaderboard")) }
        }
        board?.let { shown ->
            val ranks = run {
                val positions = mutableMapOf<Int, Int>()
                shown.top.mapIndexed { index, row -> positions.getOrPut(row.score) { index + 1 } }
            }
            item {
                GlassCard(highlight = true) {
                    Text(
                        shown.me?.let { localText("رتبهٔ شما  ${Fa.num(it.rank)}", "Your rank: ${Fa.num(it.rank)}") } ?: localText("هنوز امتیازی ثبت نشده است", "No points yet"),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(localText("امتیاز این هفته: ${Fa.num(shown.me?.score ?: 0)}. آغاز هفته از شنبه است.", "This week: ${Fa.num(shown.me?.score ?: 0)} points. Starts Saturday."))
                }
            }
            itemsIndexed(shown.top, key = { _, row -> row.id }) { index, row ->
                GlassCard(
                    highlight = row.id == player.id,
                    onClick = { scope.launch { open = withContext(Dispatchers.IO) { community.profile(row.id) } } },
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(Fa.num(ranks[index]), style = MaterialTheme.typography.titleLarge)
                        Avatar(row.nickname, row.avatar)
                        Text(row.nickname, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Text(Fa.num(row.score), color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        item { TextButton(onClick = { leaving = true }) { Text(localText("خروج از رتبه‌بندی و پاک کردن پروفایل", "Leave and delete profile")) } }
    }

    open?.let { profile ->
        SunSheet({ open = null }, profile.nickname) {
            Text(localText("سطح ${Fa.num(Xp.level(profile.xp))}، ${Fa.num(profile.xp)} امتیاز", "Level ${Fa.num(Xp.level(profile.xp))} · ${Fa.num(profile.xp)} XP"))
            Text(localText("امتیاز این هفته: ${Fa.num(profile.weekScore)}", "This week: ${Fa.num(profile.weekScore)}"))
            Text(localText("بهترین هفته: ${Fa.num(profile.bestWeek)}", "Best week: ${Fa.num(profile.bestWeek)}"))
            Text(localText("تعداد بیداری موفق: ${Fa.num(profile.wakes)}", "Successful wakes: ${Fa.num(profile.wakes)}"))
        }
    }

    if (leaving && player != null) {
        ConfirmDialog(
            title = localText("پروفایل حذف شود؟", "Delete profile?"),
            text = localText("نام و امتیاز شما برای همیشه از سرور حذف می‌شوند. امتیاز روی دستگاه باقی می‌ماند.", "Your name and points will be deleted from the server. Local points are kept."),
            confirm = localText("حذف", "Delete"),
            dismiss = localText("انصراف", "Cancel"),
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
        localText("عضویت", "Join"),
        summary = localText("نام مستعار، رنگ پروفایل، زمان زنگ‌های موفق این هفته، تعداد تعویق‌ها و سطح مأموریت‌ها به سرور ارسال می‌شوند. ", "Your nickname, avatar color, successful alarm times this week, snooze counts and mission levels are sent to the server. ") +
            localText("نام، امتیاز و آمار بیداری عمومی است.", "Your nickname, score and wake statistics are public."),
    ) {
        PrivacyButton()
        OutlinedTextField(
            name,
            { name = it.take(20) },
            Modifier.fillMaxWidth(),
            label = { Text(localText("نام مستعار", "Nickname")) },
            singleLine = true,
        )
        if (failed) {
            Text(localText("نام مستعار باید ۲ تا ۲۰ نویسه باشد. اتصال اینترنت را بررسی کنید.", "Use 2–20 characters and check your connection."), color = MaterialTheme.colorScheme.error)
        }
        PrimaryButton(
            localText("موافقم و عضو می‌شوم", "Agree and join"),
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
