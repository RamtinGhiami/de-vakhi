package com.devakhi.app.missions

import com.devakhi.app.core.localText

import android.hardware.Sensor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import com.devakhi.app.core.MissionConfig
import kotlinx.coroutines.delay

@Composable
internal fun LightMission(
    config: MissionConfig,
    scope: MissionScope,
    room: Dp,
    onBroken: () -> Unit,
    onSilent: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val sensor = remember { MissionSupport.sensor(context, Sensor.TYPE_LIGHT) }
    val gate = remember { LightGate(config.count, config.difficulty) }
    val current by rememberUpdatedState(scope)
    val silent by rememberUpdatedState(onSilent)
    var step by remember { mutableStateOf(gate.step) }
    var held by remember { mutableIntStateOf(0) }
    var heard by remember { mutableStateOf(false) }

    SensorListener(sensor, onBroken) { event ->
        heard = true
        gate.reading(event.values[0])
    }
    LaunchedEffect(Unit) {
        var waited = 0L
        while (gate.step != LightGate.Step.DONE) {
            delay(TICK)
            waited += TICK
            silent(!heard && waited >= 10_000)
            gate.tick(TICK)
            if (gate.heldSeconds > held || gate.step != step) current.onActivity()
            step = gate.step
            held = gate.heldSeconds
        }
        current.onDone()
    }

    CountRing(held.coerceAtMost(config.count), config.count, room)
    Hint(
        when (step) {
            LightGate.Step.SETTLE -> localText("بذار نور اتاق رو ببینم", "Checking light")
            LightGate.Step.COVER -> localText("این‌جا که روشنه! با دستت بالای گوشی رو بپوشون", "Cover the light sensor at the top")
            LightGate.Step.SHINE ->
                if (held == 0) localText("حالا نور می‌خوام: چراغ رو روشن کن یا برو جلوی نور", "Turn on a light or move into daylight") else localText("خوبه، همین‌جا نگهش دار", "Hold it there")
            LightGate.Step.DONE -> localText("آفرین!", "Well done!")
        },
        warning = step == LightGate.Step.COVER,
    )
}

private const val TICK = 200L
