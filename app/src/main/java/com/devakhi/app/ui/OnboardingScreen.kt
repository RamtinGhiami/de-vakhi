package com.devakhi.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.devakhi.app.core.Fa
import com.devakhi.app.core.MissionType
import com.devakhi.app.missions.iconRes

private const val PAGES = 3

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val last = page == PAGES - 1
    BackHandler(enabled = page > 0) { page-- }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SupportNote("${Fa.num(page + 1)} از ${Fa.num(PAGES)}")
                if (!last) TextButton(onDone, Modifier.heightIn(min = 48.dp)) { Text("رد شدن") }
            }
            // Every page starts at its top.
            key(page) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (page) {
                        0 -> Welcome()
                        1 -> Permissions()
                        else -> TryIt()
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                { if (last) onDone() else page++ },
                Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = MaterialTheme.shapes.large,
            ) { Text(if (last) "بریم سراغ زنگ‌ها" else "بعدی") }
        }
    }
}

@Composable
private fun Welcome() {
    Spacer(Modifier.height(24.dp))
    Text(
        "د وخی!",
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.displayMedium,
        color = MaterialTheme.colorScheme.primary,
    )
    Text("زنگی که تا پا نشی، ول‌کن نیست.", style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(12.dp))
    Point(rememberVectorPainter(Icons.Filled.Notifications), "سر وقت زنگ می‌زنه", "حتی وقتی گوشی قفل یا بی‌صداست.")
    Point(
        painterResource(MissionType.MATH.iconRes()),
        "با مأموریت خاموش می‌شه",
        "پازل ریاضی، راه رفتن، تکون دادن گوشی و چند تای دیگه.",
    )
    Point(rememberVectorPainter(Icons.Filled.CheckCircle), "حواسش بهت هست", "اگه بخوای، چند دقیقه بعد می‌پرسه هنوز بیداری یا نه.")
}

@Composable
private fun Point(icon: Painter, title: String, detail: String) {
    Row(Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Icon(icon, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.secondary)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            SupportNote(detail)
        }
    }
}

@Composable
private fun Permissions() {
    PageTitle("چند تا اجازه لازم دارم")
    SupportNote("تا زنگ هیچ‌وقت جا نمونه. بعداً هم از تنظیمات، «سلامت زنگ» پیداشون می‌کنی.")
    HealthItems()
}

@Composable
private fun TryIt() {
    PageTitle("یه بار امتحانش کن")
    SupportNote("دکمه رو بزن و گوشی رو قفل کن. ۱۰ ثانیه بعد زنگ می‌خوره و با یه مسئلهٔ آسون قطع می‌شه.")
    TestRingButton()
    SupportNote("چند تا زنگ آماده هم برات گذاشتم. همه‌شون خاموشن؛ هرکدوم رو خواستی روشن کن.")
}

@Composable
private fun PageTitle(text: String) =
    Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
