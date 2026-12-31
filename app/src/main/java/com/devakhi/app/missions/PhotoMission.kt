package com.devakhi.app.missions

import com.devakhi.app.core.localText

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.camera.core.ImageProxy
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devakhi.app.core.MissionConfig
import com.devakhi.app.core.Store
import com.devakhi.app.ui.design.PrimaryButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

private const val TRIES_BEFORE_HELP = 5

private class Reference(val bitmap: Bitmap, val picture: Luminance)

@Composable
internal fun PhotoMission(config: MissionConfig, scope: MissionScope, room: Dp, onBroken: () -> Unit) {
    val broken by rememberUpdatedState(onBroken)
    var tries by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    val wanted = remember { AtomicBoolean() }
    val reference by produceState<Reference?>(null, config.photo) {
        val loaded = withContext(Dispatchers.IO) { load(config.photo) }
        loaded?.let { value = it } ?: broken()
    }

    Box(
        Modifier
            .height((room - 180.dp).coerceIn(240.dp, 420.dp))
            .aspectRatio(3f / 4f)
            .clip(MaterialTheme.shapes.large),
    ) {
        CameraView(
            analyze = { image ->
                val target = reference
                if (target != null && wanted.getAndSet(false)) {
                    val same = PhotoMatcher.matches(target.picture, grey(image), config.difficulty)
                    val done: () -> Unit = {
                        busy = false
                        if (same) scope.onDone() else tries++
                    }
                    done
                } else {
                    image.close()
                    null
                }
            },
            onFailure = onBroken,
            modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f),
        )
        reference?.let {
            Image(
                it.bitmap.asImageBitmap(),
                contentDescription = localText("عکسی که ثبت کردی", "Reference photo"),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .width(84.dp)
                    .aspectRatio(3f / 4f)
                    .clip(MaterialTheme.shapes.small)
                    .border(1.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small)
                    .alpha(0.75f),
            )
        }
    }
    Hint(
        when {
            busy -> localText("دارم نگاه می‌کنم…", "Checking…")
            tries >= TRIES_BEFORE_HELP ->
                localText("دقیقاً همون‌جا وایسا، گوشی رو مثل عکس کوچیک نگه دار، چراغ رو روشن کن و دوباره بگیر", "Match the position, angle and lighting")
            tries > 0 -> localText("این اون‌جا نیست، دوباره امتحان کن", "Try the same location again")
            else -> localText("از همون جایی که ثبت کردی عکس بگیر", "Match the reference photo")
        },
        warning = tries > 0 && !busy,
    )
    PrimaryButton(
        localText("عکس بگیر", "Take photo"),
        onClick = {
            // Endless tapping must not keep the alarm quiet.
            if (tries < TRIES_BEFORE_HELP) scope.onActivity()
            busy = true
            wanted.set(true)
        },
        modifier = Modifier.fillMaxWidth(),
        enabled = !busy && reference != null,
    )
}

/**
 * Camera and shutter for registering the picture of the photo mission. [onSaved] gets the file name
 * inside [Store.photosDir]; [onFailure] is called if the camera cannot be used. The camera
 * permission has to be granted before. Older pictures are left alone, as the edit may be cancelled.
 */
@Composable
fun PhotoCapture(onSaved: (fileName: String) -> Unit, onFailure: () -> Unit, modifier: Modifier = Modifier) {
    val saved by rememberUpdatedState(onSaved)
    var problem by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val wanted = remember { AtomicBoolean() }

    Column(
        modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CameraView(
            analyze = { image ->
                if (wanted.getAndSet(false)) {
                    val picture = grey(image)
                    val detailed = PhotoMatcher.isDetailed(picture)
                    val name = if (detailed) save(picture) else null
                    val done: () -> Unit = {
                        busy = false
                        when {
                            name != null -> saved(name)
                            !detailed -> problem = localText("خیلی ساده یا تاریکه؛ یه جای پرجزئیات‌تر رو بگیر", "Choose a brighter, more detailed scene")
                            else -> problem = localText("ذخیره نشد، دوباره بگیر", "Could not save. Try again.")
                        }
                        Unit
                    }
                    done
                } else {
                    image.close()
                    null
                }
            },
            onFailure = onFailure,
            modifier = Modifier.weight(1f, fill = false).aspectRatio(3f / 4f).clip(MaterialTheme.shapes.large),
        )
        Hint(problem.ifEmpty { localText("از جایی عکس بگیر که برای رسیدن بهش باید پاشی", "Choose somewhere away from bed") }, warning = problem.isNotEmpty())
        PrimaryButton(
            localText("ثبت عکس", "Save photo"),
            onClick = {
                problem = ""
                busy = true
                wanted.set(true)
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
        )
    }
}

/** The upright grey picture of a camera frame; closes it. */
private fun grey(image: ImageProxy): Luminance = image.use {
    val plane = it.planes[0]
    Luminance.of(plane.buffer, plane.rowStride, plane.pixelStride, it.width, it.height)
        .rotated(it.imageInfo.rotationDegrees)
}

private fun save(picture: Luminance): String? {
    val colors = IntArray(picture.pixels.size) {
        val v = picture.pixels[it].toInt() and 0xFF
        0xFF000000.toInt() or (v shl 16) or (v shl 8) or v
    }
    val bitmap = Bitmap.createBitmap(colors, picture.width, picture.height, Bitmap.Config.ARGB_8888)
    val name = "photo-${System.currentTimeMillis()}.jpg"
    return try {
        File(Store.photosDir(), name).outputStream().use {
            if (bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it)) name else null
        }
    } catch (e: IOException) {
        Log.e("PhotoCapture", "cannot save the picture", e)
        null
    }
}

private fun load(name: String?): Reference? {
    if (name.isNullOrBlank()) return null
    val bitmap = BitmapFactory.decodeFile(File(Store.photosDir(), name).path) ?: return null
    val colors = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(colors, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    // The picture is grey, so any one channel is its brightness.
    val pixels = ByteArray(colors.size) { colors[it].toByte() }
    return Reference(bitmap, Luminance(pixels, bitmap.width, bitmap.height))
}
