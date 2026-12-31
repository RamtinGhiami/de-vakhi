package com.devakhi.app.missions

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import com.devakhi.app.core.MissionConfig

@Composable
internal fun StepsMission(config: MissionConfig, scope: MissionScope, room: Dp, onBroken: () -> Unit) {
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
            cheating && scope.evil -> "تقلب نداریم! از اول راه برو"
            cheating -> "تقلب نداریم! راه برو"
            steps == 0 -> "گوشی رو دستت بگیر و راه بیفت"
            else -> "خوبه، همین‌طوری برو"
        },
        warning = cheating,
    )
}

@Composable
internal fun ShakeMission(config: MissionConfig, scope: MissionScope, room: Dp, onBroken: () -> Unit) {
    val counter = remember { ShakeCounter(config.difficulty) }
    var shakes by remember { mutableIntStateOf(0) }

    SensorListener(accelerometer(), onBroken) { event ->
        counter.add(event.timestamp, event.values[0], event.values[1], event.values[2])
        if (counter.shakes > shakes) {
            shakes = counter.shakes
            scope.onActivity()
            if (shakes >= config.count) scope.onDone()
        }
    }

    CountRing(shakes.coerceAtMost(config.count), config.count, room)
    Hint(if (shakes == 0) "گوشی رو محکم بگیر و تکونش بده" else "محکم‌تر! خواب داره می‌پره")
}

@Composable
internal fun SquatMission(config: MissionConfig, scope: MissionScope, room: Dp, onBroken: () -> Unit) {
    val counter = remember { SquatCounter() }
    var squats by remember { mutableIntStateOf(0) }

    SensorListener(accelerometer(), onBroken) { event ->
        counter.add(event.timestamp, event.values[0], event.values[1], event.values[2])
        if (counter.squats > squats) {
            squats = counter.squats
            scope.onActivity()
            if (squats >= config.count) scope.onDone()
        }
    }

    CountRing(squats.coerceAtMost(config.count), config.count, room)
    Hint(if (squats == 0) "گوشی رو بچسبون به سینه‌ت، بشین و پاشو" else "عالیه، کامل بشین و کامل پاشو")
}

@Composable
private fun accelerometer(): Sensor? {
    val context = LocalContext.current
    return remember { MissionSupport.sensor(context, Sensor.TYPE_ACCELEROMETER) }
}

/** Listens while it is on the screen. [onBroken] is called if the phone refuses the sensor. */
@Composable
private fun SensorListener(sensor: Sensor?, onBroken: () -> Unit, onEvent: (SensorEvent) -> Unit) {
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
