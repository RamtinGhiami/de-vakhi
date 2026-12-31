package com.devakhi.app.ui

import com.devakhi.app.core.localText

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.devakhi.app.R
import com.devakhi.app.core.Challenge
import com.devakhi.app.core.Fa
import com.devakhi.app.core.HistoryEntry
import com.devakhi.app.ui.design.ChoiceChips
import com.devakhi.app.ui.design.PrimaryButton
import com.devakhi.app.ui.design.SecondaryButton
import com.devakhi.app.ui.design.SectionCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val invitationUrl get() = if (com.devakhi.app.BuildConfig.BAZAAR)
    "https://cafebazaar.ir/app/${com.devakhi.app.BuildConfig.APPLICATION_ID}" else SITE

@Composable
internal fun ChallengeCard(history: List<HistoryEntry>, now: Long) {
    var challenge by rememberSaveable { mutableStateOf(Challenge.ROUTINE) }
    var busy by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val messages = LocalMessages.current
    val scope = rememberCoroutineScope()
    val days = remember(history, now, challenge) { challenge.days(history, now) }
    val progress = localText("${Fa.num(days)} از ${Fa.num(challenge.goal)} روز", "${Fa.num(days)} of ${Fa.num(challenge.goal)} days")
    val rule = when (challenge) {
        Challenge.ROUTINE -> localText("بیداری موفق", "successful wake-ups")
        Challenge.MOVE -> localText("بیداری با قدم، اسکات یا شنا", "steps, squats or push-ups")
        Challenge.PROMPT -> localText("بیداری بدون تعویق زنگ", "no snooze")
    }
    fun share(picture: Boolean) {
        val selected = challenge
        busy = true
        scope.launch {
            try {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = if (picture) "image/png" else "text/plain"
                    val invite = localText("چالش ${Fa.num(selected.goal)} روز $rule در یک هفته. با من همراه می‌شی؟", "Join my weekly challenge: ${Fa.num(selected.goal)} days of $rule.")
                    putExtra(Intent.EXTRA_TEXT, "${selected.slogan}\n$invite\n$invitationUrl")
                }
                if (picture) {
                    val uri = withContext(Dispatchers.IO) { makeCard(context, selected, days) }
                    send.putExtra(Intent.EXTRA_STREAM, uri)
                    send.clipData = ClipData.newRawUri("challenge", uri)
                    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(send, localText("دعوت به چالش", "Invite to challenge")))
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                messages?.show(localText("اشتراک‌گذاری ممکن نشد.", "Sharing unavailable."))
            } finally {
                busy = false
            }
        }
    }
    SectionCard(localText("چالش هفته", "Weekly challenge"), summary = localText("از شنبه تا جمعه به وقت تهران، هر روز یک بار", "Saturday to Friday, Tehran time. Once a day.")) {
        ChoiceChips(Challenge.entries.map { it to it.title }, challenge, { challenge = it })
        Text(challenge.slogan, style = MaterialTheme.typography.titleMedium)
        Text("$rule  ·  $progress")
        LinearProgressIndicator(progress = { days.toFloat() / challenge.goal }, modifier = Modifier.fillMaxWidth())
        if (days == challenge.goal) Text(localText("چالش کامل شد", "Challenge complete"), color = MaterialTheme.colorScheme.tertiary)
        PrimaryButton(localText("دعوت از دوستان", "Invite friends"), { share(false) }, Modifier.fillMaxWidth(), enabled = !busy)
        SecondaryButton(localText("اشتراک کارت پیشرفت", "Share progress card"), { share(true) }, Modifier.fillMaxWidth(), enabled = !busy)
        SupportNote(localText("کارت فقط شامل نام چالش و پیشرفت شماست. دعوت‌نامه پیوند پروژه را دارد.", "Only the challenge and progress appear on the card. The invitation includes the app link."))
    }
}

internal fun makeCard(context: Context, challenge: Challenge, days: Int): android.net.Uri {
    val directory = File(context.cacheDir, "challenges").apply { mkdirs() }
    directory.listFiles()?.filter { it.lastModified() < System.currentTimeMillis() - 86400000L }
        ?.forEach { it.delete() }
    val file = File.createTempFile("challenge-", ".png", directory)
    val image = androidx.core.graphics.createBitmap(1080, 1350)
    try {
        val canvas = Canvas(image)
        canvas.drawColor(0xFF091421.toInt())
        val copper = 0xFFF2BC83.toInt()
        val white = 0xFFF8EDE0.toInt()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = context.resources.getFont(R.font.vazirmatn_bold)
            textAlign = Paint.Align.CENTER
        }
        fun line(text: String, y: Float, size: Float, tint: Int) {
            paint.color = tint
            paint.textSize = size
            if (paint.measureText(text) > 950f) paint.textSize *= 950f / paint.measureText(text)
            canvas.drawText(text, 540f, y, paint)
        }
        context.getDrawable(R.drawable.brand)?.apply {
            setBounds(420, 50, 660, 290)
            canvas.save()
            canvas.clipPath(android.graphics.Path().apply { addRoundRect(420f, 50f, 660f, 290f, 60f, 60f, android.graphics.Path.Direction.CW) })
            draw(canvas)
            canvas.restore()
        }
        line(localText("د وخی!", "De Vakhi!"), 385f, 76f, copper)
        line(localText("چالش هفته", "Weekly challenge"), 530f, 46f, white)
        line(challenge.title, 660f, 94f, white)
        line(localText("${Fa.num(days)} از ${Fa.num(challenge.goal)} روز", "${Fa.num(days)} of ${Fa.num(challenge.goal)} days"), 850f, 100f, copper)
        val step = 860f / challenge.goal
        repeat(challenge.goal) { index ->
            paint.color = if (index < days) copper else 0xFF33475B.toInt()
            val x = 970f - index * step
            canvas.drawRoundRect(x - step + 10, 920f, x - 10, 944f, 12f, 12f, paint)
        }
        line(challenge.slogan, 1120f, 56f, white)
        line(localText("تو هم به چالش بپیوند", "Join the challenge"), 1230f, 44f, copper)
        file.outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    } finally {
        image.recycle()
    }
    return FileProvider.getUriForFile(context, "${context.packageName}.cards", file)
}
