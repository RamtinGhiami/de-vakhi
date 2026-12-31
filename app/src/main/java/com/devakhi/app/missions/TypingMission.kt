package com.devakhi.app.missions

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.devakhi.app.core.MissionConfig
import kotlin.random.Random

@Composable
internal fun TypingMission(config: MissionConfig, scope: MissionScope) {
    val sentences = remember { TypingText.sentences.shuffled(Random(scope.seed)).take(config.count) }
    var round by remember { mutableIntStateOf(0) }
    var typed by remember { mutableStateOf("") }
    var pasted by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val target = sentences[round]
    val mistake = TypingText.hasMistake(target, typed)
    val colors = MaterialTheme.colorScheme

    LaunchedEffect(Unit) { focus.requestFocus() }

    RoundHeader("جملهٔ", round, sentences.size)
    Surface(shape = MaterialTheme.shapes.large, color = colors.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        val matched = TypingText.matchedLength(target, typed)
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = colors.tertiary)) { append(target.take(matched)) }
                append(target.drop(matched))
            },
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        )
    }
    OutlinedTextField(
        value = typed,
        onValueChange = { text ->
            pasted = TypingText.isPaste(target, typed, text)
            if (!pasted && text != typed) {
                scope.onActivity()
                typed = text
                if (TypingText.matches(target, text)) {
                    if (round + 1 >= sentences.size) {
                        scope.onDone()
                    } else {
                        round++
                        typed = ""
                    }
                }
            }
        },
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        textStyle = MaterialTheme.typography.titleLarge,
        placeholder = { Text("همین جمله رو این‌جا بنویس") },
        isError = mistake,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
        maxLines = 3,
        shape = MaterialTheme.shapes.medium,
    )
    Hint(
        when {
            pasted -> "کپی‌پیست نداریم! خودت بنویس"
            mistake -> "یه جاش غلطه، از آخرِ قسمت رنگی درستش کن"
            else -> ""
        },
        warning = pasted || mistake,
    )
}
