package com.devakhi.app.missions

import com.devakhi.app.core.localText

import androidx.camera.core.ExperimentalGetImage
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devakhi.app.core.Fa
import com.devakhi.app.core.MissionConfig
import com.devakhi.app.core.MissionType
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark as L
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import kotlin.math.*

/** Require two stable frames at extension, flexion and extension again. */
internal class RepCounter {
    private var phase = 0
    private var frames = 0
    private var last = 0L
    fun sample(angle: Double?, millis: Long): Boolean {
        if (millis - last > 1300) { phase = 0; frames = 0 }
        if (angle == null) { frames = 0; return false }
        last = millis
        val ready = if (phase == 1) angle < 112 else angle > 153
        frames = if (ready) frames + 1 else 0
        if (frames < 2) return false
        frames = 0
        if (++phase < 3) return false
        phase = 1
        return true
    }
}

private fun Pose.angle(push: Boolean): Double? {
    for (side in 0..1) {
        val ids = if (push) intArrayOf(L.LEFT_SHOULDER, L.LEFT_ELBOW, L.LEFT_WRIST, L.LEFT_HIP, L.LEFT_ANKLE)
            else intArrayOf(L.LEFT_HIP, L.LEFT_KNEE, L.LEFT_ANKLE, L.LEFT_SHOULDER)
        val p = ids.asList().mapNotNull { getPoseLandmark(it + side)?.takeIf { l -> l.inFrameLikelihood >= 0.7f }?.position }
        if (p.size != ids.size) continue
        val (a, b, c, d) = p
        val dx = abs(a.x - d.x)
        val dy = abs(a.y - d.y)
        if (push && (dx < dy || abs(a.x - p[4].x) < dx * 1.5f || c.y <= a.y)) continue
        if (!push && (dy < dx * 0.55f || c.y <= a.y || d.y >= a.y)) continue
        if (hypot(a.x - b.x, a.y - b.y) < 18 || hypot(c.x - b.x, c.y - b.y) < 18) continue
        val diff = atan2(a.y - b.y, a.x - b.x) - atan2(c.y - b.y, c.x - b.x)
        return Math.toDegrees(acos(cos(diff.toDouble())))
    }
    return null
}

@androidx.annotation.OptIn(ExperimentalGetImage::class)
@Composable
internal fun PoseMission(config: MissionConfig, scope: MissionScope, room: Dp, broken: () -> Unit) {
    val detector = remember {
        runCatching { PoseDetection.getClient(PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.STREAM_MODE).build()) }.getOrNull()
    }
    if (detector == null) { LaunchedEffect(Unit) { broken() }; return }
    DisposableEffect(detector) { onDispose { detector.close() } }
    val counter = remember { RepCounter() }
    var count by remember { mutableIntStateOf(0) }
    var visible by remember { mutableStateOf(false) }
    Text(localText("${config.type.title()}  ·  ${Fa.num(count)} از ${Fa.num(config.count)}", "${config.type.title()} · ${Fa.num(count)} of ${Fa.num(config.count)}"), style = MaterialTheme.typography.titleLarge)
    Text(if (visible) localText("حرکت را کامل کنید و به وضعیت آغاز برگردید.", "Complete the movement and return to the start.") else localText("گوشی را ثابت بگذارید. تمام بدن از پهلو در نور کافی دیده شود.", "Keep the phone steady. Show your full body from the side in good light."))
    CameraView(
        analyze = { frame ->
            try {
                val image = checkNotNull(frame.image)
                val input = InputImage.fromMediaImage(image, frame.imageInfo.rotationDegrees)
                val angle = Tasks.await(detector.process(input)).angle(config.type == MissionType.PUSH_UP)
                val completed = counter.sample(angle, android.os.SystemClock.elapsedRealtime())
                val update: () -> Unit = {
                    visible = angle != null
                    if (completed) {
                        scope.onActivity()
                        count++
                        if (count >= config.count) scope.onDone()
                    }
                }
                update
            } catch (_: Exception) {
                broken
            } finally { frame.close() }
        },
        onFailure = broken,
        modifier = Modifier.fillMaxWidth().height((room * 0.53f).coerceIn(145.dp, 340.dp)),
        front = true,
    )
    Text(localText("پردازش روی دستگاه انجام می‌شود. فیلمی ذخیره نمی‌شود.", "Processed on your device. No video saved."), style = MaterialTheme.typography.bodySmall)
}
