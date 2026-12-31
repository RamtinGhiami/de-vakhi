package com.devakhi.app.missions

import com.devakhi.app.core.localText

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.devakhi.app.core.MissionConfig
import com.devakhi.app.core.MissionType
import kotlinx.coroutines.delay

/**
 * Runs one mission. If its height is limited by the parent it scrolls by itself, otherwise the
 * parent has to scroll.
 */
@Composable
fun MissionHost(config: MissionConfig, scope: MissionScope, modifier: Modifier = Modifier) {
    key(scope.seed, config) { Host(config, scope, modifier) }
}

@Composable
private fun Host(config: MissionConfig, scope: MissionScope, modifier: Modifier) {
    val context = LocalContext.current
    val outer by rememberUpdatedState(scope)
    var active by remember { mutableStateOf(MissionSupport.orFallback(context, config)) }
    var offerMath by remember { mutableStateOf(false) }
    var sensorSilent by remember { mutableStateOf(false) }
    val inner = remember {
        var finished = false
        MissionScope(
            seed = scope.seed,
            evil = scope.evil,
            onActivity = { outer.onActivity() },
            onDone = {
                // Sensors and cameras may report once more before the screen changes.
                if (!finished) {
                    finished = true
                    outer.onDone()
                }
            },
            onMotion = { outer.onMotion() },
        )
    }
    val onBroken = { active = MissionSupport.mathInstead(config) }

    LaunchedEffect(Unit) {
        delay(if (scope.evil) 120_000L else 45_000L)
        offerMath = true
    }

    BoxWithConstraints(modifier.imePadding().fillMaxWidth(), contentAlignment = Alignment.Center) {
        val limited = constraints.hasBoundedHeight
        val room = if (limited) maxHeight else 480.dp
        val scroll = rememberScrollState()
        Column(
            modifier = (if (limited) Modifier.verticalScroll(scroll) else Modifier)
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            key(active) {
                when (active.type) {
                    MissionType.MATH -> MathMission(active, inner, room)
                    MissionType.MEMORY -> MemoryMission(active, inner, room)
                    MissionType.ORDER -> OrderMission(active, inner, room)
                    MissionType.TYPING -> TypingMission(active, inner)
                    MissionType.STEPS -> StepsMission(active, inner, room, onBroken) { sensorSilent = it }
                    MissionType.SHAKE -> ShakeMission(active, inner, room, onBroken) { sensorSilent = it }
                    MissionType.SQUAT -> SquatMission(active, inner, room, onBroken) { sensorSilent = it }
                    MissionType.BARCODE -> BarcodeMission(active, inner, room, onBroken)
                    MissionType.SEQUENCE -> SequenceMission(active, inner, room)
                    MissionType.LIGHT -> LightMission(active, inner, room, onBroken) { sensorSilent = it }
                    MissionType.CAMERA_SQUAT, MissionType.PUSH_UP -> PoseMission(active, inner, room, onBroken)
                    MissionType.PHOTO -> PhotoMission(active, inner, room, onBroken)
                }
            }
            // Movements have to happen as long as the sensor works; the others get a way out in time.
            val offer = when (active.type) {
                MissionType.MATH -> false
                MissionType.STEPS, MissionType.SHAKE, MissionType.SQUAT -> sensorSilent
                MissionType.LIGHT -> offerMath || sensorSilent
                else -> offerMath
            }
            if (offer) {
                TextButton(
                    onClick = {
                        active = MissionConfig(
                            MissionType.MATH,
                            // Never the legendary level as a way out.
                            difficulty = 2,
                            count = 5,
                        )
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(localText("نمی‌شه؟ به‌جاش ریاضی حل کن", "Having trouble? Solve math instead"), textAlign = TextAlign.Center)
                }
            }
        }
    }
}
