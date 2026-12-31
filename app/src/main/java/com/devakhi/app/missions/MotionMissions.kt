package com.devakhi.app.missions

import com.devakhi.app.core.localText

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
internal fun StepsMission(
    config: MissionConfig,
    scope: MissionScope,
    room: Dp,
    onBroken: () -> Unit,
    onSilent: (Boolean) -> Unit,
) {
    val pulse = rememberPulse(scope, onSilent)
    val context = LocalContext.current
    var stepSensor by remember { mutableStateOf(MissionSupport.stepSensor(context)) }
    val detector = remember(stepSensor) { StepDetector(hardware = stepSensor != null) }
    var steps by remember { mutableIntStateOf(0) }
    var cheating by remember { mutableStateOf(false) }

    fun update() {
        if (detector.shaking && scope.evil) detector.reset()
        cheating = detector.shaking
        if (detector.steps > steps) scope.onActivity()
        steps = detector.steps
        if (steps >= config.count) scope.onDone()
    }

    SensorListener(accelerometer(), onBroken) { event ->
        pulse.hit()
        detector.add(event.timestamp, event.values[0], event.values[1], event.values[2])
        update()
    }
    stepSensor?.let { sensor ->
        SensorListener(sensor, onBroken = { stepSensor = null }) {
            detector.addHardwareStep()
            update()
        }
    }

    CountRing(steps.coerceAtMost(config.count), config.count, room)
    Hint(
        when {
            cheating && scope.evil -> localText("تقلب نداریم! از اول راه برو", "Start walking again")
            cheating -> localText("تقلب نداریم! راه برو", "Walk instead of shaking")
            steps == 0 -> localText("گوشی رو دستت بگیر و راه بیفت", "Hold the phone and start walking")
            else -> localText("خوبه، همین‌طوری برو", "Keep going")
        },
        warning = cheating,
    )
}

@Composable
internal fun ShakeMission(
    config: MissionConfig,
    scope: MissionScope,
    room: Dp,
    onBroken: () -> Unit,
    onSilent: (Boolean) -> Unit,
) {
    val pulse = rememberPulse(scope, onSilent)
    val counter = remember { ShakeCounter(config.difficulty) }
    var shakes by remember { mutableIntStateOf(0) }

    SensorListener(accelerometer(), onBroken) { event ->
        pulse.hit()
        counter.add(event.timestamp, event.values[0], event.values[1], event.values[2])
        if (counter.shakes > shakes) {
            shakes = counter.shakes
            scope.onActivity()
            if (shakes >= config.count) scope.onDone()
        }
    }

    CountRing(shakes.coerceAtMost(config.count), config.count, room)
    Hint(if (shakes == 0) localText("گوشی رو محکم بگیر و تکونش بده", "Hold firmly and shake") else localText("محکم‌تر! خواب داره می‌پره", "Keep shaking"))
}

@Composable
internal fun SquatMission(
    config: MissionConfig,
    scope: MissionScope,
    room: Dp,
    onBroken: () -> Unit,
    onSilent: (Boolean) -> Unit,
) {
    val pulse = rememberPulse(scope, onSilent)
    val counter = remember { SquatCounter() }
    var squats by remember { mutableIntStateOf(0) }

    SensorListener(accelerometer(), onBroken) { event ->
        pulse.hit()
        counter.add(event.timestamp, event.values[0], event.values[1], event.values[2])
        if (counter.squats > squats) {
            squats = counter.squats
            scope.onActivity()
            if (squats >= config.count) scope.onDone()
        }
    }

    CountRing(squats.coerceAtMost(config.count), config.count, room)
    Hint(if (squats == 0) localText("گوشی رو بچسبون به سینه‌ت، بشین و پاشو", "Hold the phone against your chest and squat") else localText("عالیه، کامل بشین و کامل پاشو", "Complete a full squat"))
}

/** When the accelerometer last spoke. Not Compose state: it changes a hundred times a second. */
private class Pulse {
    var last = 0L

    fun hit() {
        last = SystemClock.elapsedRealtime()
    }
}

/**
 * Keeps the vibration off while samples arrive, and reports through [onSilent] whether none has
 * arrived for ten seconds, which is the only reason to offer a way around a motion mission.
 */
@Composable
private fun rememberPulse(scope: MissionScope, onSilent: (Boolean) -> Unit): Pulse {
    val pulse = remember { Pulse() }
    val current by rememberUpdatedState(scope)
    val silent by rememberUpdatedState(onSilent)
    LaunchedEffect(Unit) {
        val start = SystemClock.elapsedRealtime()
        while (true) {
            delay(1000)
            val now = SystemClock.elapsedRealtime()
            if (pulse.last > 0 && now - pulse.last < 1500) current.onMotion()
            silent(now - maxOf(pulse.last, start) >= 10_000)
        }
    }
    return pulse
}

@Composable
private fun accelerometer(): Sensor? {
    val context = LocalContext.current
    return remember { MissionSupport.sensor(context, Sensor.TYPE_ACCELEROMETER) }
}

/** Listens while it is on the screen. [onBroken] is called if the phone refuses the sensor. */
@Composable
internal fun SensorListener(sensor: Sensor?, onBroken: () -> Unit, onEvent: (SensorEvent) -> Unit) {
    val context = LocalContext.current
    val broken by rememberUpdatedState(onBroken)
    val receive by rememberUpdatedState(onEvent)
    DisposableEffect(sensor) {
        val manager = context.getSystemService(SensorManager::class.java)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) = receive(event)
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        val listening = sensor != null && manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        if (!listening) broken()
        onDispose { manager.unregisterListener(listener) }
    }
}
