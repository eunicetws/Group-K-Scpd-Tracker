/*
 * The camera that reads QR codes.
 */
package com.example.myapplication.ui.attendance.component

import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview as CameraPreview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors

/**
 * The camera picture, reading QR codes. It calls onText for the first code it sees.
 *
 * @param onText Called once with the code's text.
 */
@Composable
fun QrCamera(onText: (String) -> Unit) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity ?: return
    val found by rememberUpdatedState(onText)
    // Compatible mode draws the picture in order with the page, so the controls stay on top of it
    val preview = remember {
        PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE }
    }

    DisposableEffect(Unit) {
        val worker = Executors.newSingleThreadExecutor()
        val main = ContextCompat.getMainExecutor(context)
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var closed = false
        var done = false

        providerFuture.addListener({
            if (closed) {
                return@addListener
            }
            val provider = providerFuture.get()
            val picture = CameraPreview.Builder().build()
            picture.surfaceProvider = preview.surfaceProvider
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            val reader = MultiFormatReader().apply {
                setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)))
            }
            analysis.setAnalyzer(worker) { image ->
                val text = readQr(reader, image)
                image.close()
                if (text != null) {
                    main.execute {
                        if (!done && !closed) {
                            done = true
                            found(text)
                        }
                    }
                }
            }
            try {
                provider.unbindAll()
                provider.bindToLifecycle(activity, CameraSelector.DEFAULT_BACK_CAMERA, picture, analysis)
            } catch (e: Exception) {
                print("Error: $e")
            }
        }, main)

        onDispose {
            closed = true
            if (providerFuture.isDone) {
                providerFuture.get().unbindAll()
            }
            worker.shutdown()
        }
    }

    AndroidView(factory = { preview }, modifier = Modifier.fillMaxSize())
}

/**
 * Looks for a QR code in one camera picture.
 *
 * @param reader The ZXing reader.
 * @param image The picture, its first plane is the brightness of each pixel.
 * @return The code's text, or null if there is none.
 */
private fun readQr(reader: MultiFormatReader, image: ImageProxy): String? {
    val plane = image.planes[0]
    val width = plane.rowStride
    val data = ByteArray(width * image.height)
    val buffer = plane.buffer
    buffer.get(data, 0, minOf(buffer.remaining(), data.size))
    val source = PlanarYUVLuminanceSource(data, width, image.height, 0, 0, image.width, image.height, false)
    return try {
        reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
    } catch (e: NotFoundException) {
        null
    } finally {
        reader.reset()
    }
}
