/*
 * Draws a QR code. Used by the committee's QR screen.
 */
package com.example.myapplication.ui.attendance.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * A QR code of a text.
 *
 * @param text What the QR holds.
 * @param modifier Layout changes from the caller.
 */
@Composable
fun QrCodeImage(text: String, modifier: Modifier = Modifier) {
    // Only rebuilt when the text changes (every 15 seconds), not on every redraw.
    val matrix = remember(text) {
        QRCodeWriter().encode(
            text,
            BarcodeFormat.QR_CODE,
            0,
            0,
            mapOf(
                EncodeHintType.MARGIN to 0,
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
            )
        )
    }

    Canvas(modifier.aspectRatio(1f)) {
        val cell = size.width / matrix.width
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                if (matrix.get(x, y)) {
                    // +1 pixel overlap so rounding never leaves thin gaps between squares
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset(x * cell, y * cell),
                        size = Size(cell + 1f, cell + 1f)
                    )
                }
            }
        }
    }
}

