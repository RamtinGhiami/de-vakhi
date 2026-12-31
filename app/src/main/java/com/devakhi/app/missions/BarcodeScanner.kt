package com.devakhi.app.missions

import com.devakhi.app.core.localText

import android.util.Log
import android.util.Size
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.devakhi.app.R
import com.devakhi.app.core.MissionType
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.isActive
import java.util.concurrent.Executors

/**
 * Camera preview that reads codes offline. [onCode] gets every code it sees, but the same one at
 * most every 1.5 seconds. It never asks for the camera permission; [onFailure] is called once if
 * the permission is missing or the camera cannot be opened.
 */
@Composable
fun BarcodeScanner(onCode: (String) -> Unit, onFailure: () -> Unit, modifier: Modifier = Modifier) {
    val report by rememberUpdatedState(onCode)
    val reader = remember { CodeReader() }
    CameraView(
        analyze = { image -> reader.read(image)?.let { code -> { report(code) } } },
        onFailure = onFailure,
        modifier = modifier,
    )
}

/**
 * The back camera with a torch button. [analyze] runs on a background thread, has to close the
 * picture, and may return something to do on the main thread.
 */
@Composable
internal fun CameraView(
    analyze: (ImageProxy) -> (() -> Unit)?,
    onFailure: () -> Unit,
    modifier: Modifier = Modifier,
    front: Boolean = false,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val work by rememberUpdatedState(analyze)
    val fail by rememberUpdatedState(onFailure)
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torch by remember { mutableStateOf(false) }
    val view = remember {
        // Only the texture-based preview respects rounded corners.
        PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE }
    }

    LaunchedEffect(owner) {
        var failed = false
        fun failOnce(cause: Throwable?) {
            if (failed) return
            failed = true
            Log.e("CameraView", "camera not available", cause)
            fail()
        }
        if (!MissionSupport.isGranted(context, MissionType.BARCODE)) {
            failOnce(null)
            return@LaunchedEffect
        }
        val main = ContextCompat.getMainExecutor(context)
        val decoder = Executors.newSingleThreadExecutor()
        // Both at 4:3, so that the preview shows what the analysed picture holds.
        val shape = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
        val preview = Preview.Builder().setResolutionSelector(shape.build()).build()
        val size = ResolutionStrategy(Size(1280, 960), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)
        val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(shape.setResolutionStrategy(size).build())
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
        analysis.setAnalyzer(decoder) { image ->
            work(image)?.let { done -> main.execute { if (isActive) done() } }
        }
        val onState = Observer<CameraState> { state ->
            val error = state.error
            if (error != null && error.type == CameraState.ErrorType.CRITICAL) failOnce(error.cause)
        }
        var provider: ProcessCameraProvider? = null
        var opened: Camera? = null
        try {
            provider = ProcessCameraProvider.awaitInstance(context)
            val back = CameraSelector.DEFAULT_BACK_CAMERA
            val selfie = CameraSelector.DEFAULT_FRONT_CAMERA
            val selector = if ((front && provider.hasCamera(selfie)) || !provider.hasCamera(back)) selfie else back
            preview.setSurfaceProvider(view.surfaceProvider)
            opened = provider.bindToLifecycle(owner, selector, preview, analysis)
            opened.cameraInfo.cameraState.observe(owner, onState)
            camera = opened
            awaitCancellation()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failOnce(e)
        } finally {
            camera = null
            opened?.cameraInfo?.cameraState?.removeObserver(onState)
            analysis.clearAnalyzer()
            provider?.unbind(preview, analysis)
            decoder.shutdown()
        }
    }

    Box(modifier.clipToBounds()) {
        AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
        val open = camera
        if (open != null && open.cameraInfo.hasFlashUnit()) {
            FilledTonalIconToggleButton(
                checked = torch,
                onCheckedChange = {
                    torch = it
                    open.cameraControl.enableTorch(it)
                },
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
            ) {
                Icon(
                    painterResource(R.drawable.ic_mission_torch),
                    contentDescription = if (torch) localText("چراغ رو خاموش کن", "Torch off") else localText("چراغ رو روشن کن", "Torch on"),
                )
            }
        }
    }
}

/** Finds codes in camera pictures. Used from one background thread only. */
private class CodeReader {
    private val zxing = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(
                    BarcodeFormat.QR_CODE, BarcodeFormat.EAN_13, BarcodeFormat.EAN_8, BarcodeFormat.UPC_A,
                    BarcodeFormat.CODE_128, BarcodeFormat.CODE_39, BarcodeFormat.DATA_MATRIX,
                ),
                DecodeHintType.TRY_HARDER to true,
            ),
        )
    }
    private var sideways = false
    private var lastCode: String? = null
    private var lastAt = 0L

    /** The text of a code, or null if there is none or it was returned a moment ago. */
    fun read(image: ImageProxy): String? {
        val picture = image.use {
            val plane = it.planes[0]
            Luminance.of(plane.buffer, plane.rowStride, plane.pixelStride, it.width, it.height)
                .rotated((it.imageInfo.rotationDegrees + if (sideways) 90 else 0) % 360)
        }
        // Every other picture is turned, for bars that lie on their side.
        sideways = !sideways
        val code = decode(picture) ?: return null
        val now = System.nanoTime()
        if (code == lastCode && now - lastAt < REPEAT_NANOS) return null
        lastCode = code
        lastAt = now
        return code
    }

    private fun decode(picture: Luminance): String? {
        val width = picture.width
        val height = picture.height
        val source = PlanarYUVLuminanceSource(picture.pixels, width, height, 0, 0, width, height, false)
        return try {
            zxing.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
        } catch (_: ReaderException) {
            null
        } catch (e: RuntimeException) {
            // ZXing stumbles over some damaged codes; the next picture may be better.
            Log.w("BarcodeScanner", "decoder failed", e)
            null
        } finally {
            zxing.reset()
        }
    }

    private companion object {
        const val REPEAT_NANOS = 1_500_000_000L
    }
}
