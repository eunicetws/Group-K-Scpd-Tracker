package com.example.myapplication.events

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.scale
import java.io.ByteArrayOutputStream
import androidx.core.graphics.createBitmap
import com.example.myapplication.events.properties.FileKind
import com.example.myapplication.events.properties.FileResult
import com.example.myapplication.events.properties.FileUpload
import com.example.myapplication.events.properties.PosterResult
import com.example.myapplication.events.properties.PosterUpload

// Currently on the free plan, so posters and files are saved as base64 in Firestore.
// If the project moves to the paid plan, upload them to a Firebase Storage bucket instead and save the download link in the same field.

/**
 * Reads posters and files that the committee picks, and turns them into base64 text that fits in Firestore.
 *
 * @property POSTER_TOO_BIG Message shown when a poster is still too big after it was made smaller.
 * @property MAXIMUM_POSTER_WIDTH Widest a poster is kept, in pixels.
 * @property MAXIMUM_POSTER_HEIGHT Tallest a poster is kept, in pixels.
 * @property MAXIMUM_POSTER_KB Biggest a poster can be after it is shrunk to a JPEG, in KB.
 * @property MAXIMUM_POSTER_BYTES The same limit in bytes.
 * @property MAXIMUM_FILE_BYTES Biggest an EPF or attachment can be, in bytes.
 * @property MAXIMUM_POSTERS Most posters one event can have.
 * @property SHRINK_QUALITY JPEG quality used when a poster has to be shrunk.
 */
object EventMedia {

    // The size of a poster after it is shrunk to a JPEG, it is made smaller until it fits
    const val MAXIMUM_POSTER_KB = 600
    const val POSTER_TOO_BIG = "This poster is too big, even after it was made smaller (maximum $MAXIMUM_POSTER_KB KB). Choose a smaller image or PDF."

    // reduce the resolution of base64 so we have enough space
    const val MAXIMUM_POSTER_WIDTH = 1080
    const val MAXIMUM_POSTER_HEIGHT = 1920

    const val MAXIMUM_POSTER_BYTES = MAXIMUM_POSTER_KB * 1024

    // Files (EPF and attachments) are saved in Firestore - 1 MB, base64 is bigger, make sure not over the limit
    const val MAXIMUM_FILE_BYTES = 700 * 1024

    const val MAXIMUM_POSTERS = 5
    const val SHRINK_QUALITY = 85

    /**
     * Checks whether a poster is a web link or base64 text.
     *
     * @param text The poster, either a link or base64 text.
     * @return True if it starts with http:// or https://, false if it is base64.
     */
    fun isLink(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.startsWith("http://")) {
            return true
        }
        if (trimmed.startsWith("https://")) {
            return true
        }
        return false
    }

    /**
     * Makes the alternative text of a poster from the event's title.
     *
     * @param eventTitle Title of the event, "Event" is used if it is blank.
     * @param posterNumber Position of the poster, starting at 1.
     * @return For an event called AI Event, "AI Event poster" for the first poster and "AI Event poster 2" for the second.
     */
    fun defaultAlternativeText(eventTitle: String, posterNumber: Int): String {
        var title = eventTitle.trim()
        if (title.isEmpty()) {
            title = "Event"
        }
        if (posterNumber <= 1) {
            return "$title poster"
        }
        return "$title poster $posterNumber"
    }

    /**
     * Works out a smaller size for an image so it is cheaper to store, keeping its shape.
     *
     * An image that already fits is not made bigger.
     *
     * @param width Width of the image in pixels.
     * @param height Height of the image in pixels.
     * @return The new width and height, or 0 and 0 if the size is not valid.
     */
    fun scaledSize(width: Int, height: Int): Pair<Int, Int> {
        if (width <= 0 || height <= 0) {
            return Pair(0, 0)
        }

        // use scale of side with the smallest scale
        val widthScale = MAXIMUM_POSTER_WIDTH.toDouble() / width
        val heightScale = MAXIMUM_POSTER_HEIGHT.toDouble() / height
        var scale = widthScale
        if (heightScale < scale) {
            scale = heightScale
        }
        if (scale > 1.0) {
            scale = 1.0
        }

        var newWidth = (width * scale).toInt()
        var newHeight = (height * scale).toInt()
        if (newWidth < 1) {
            newWidth = 1
        }
        if (newHeight < 1) {
            newHeight = 1
        }
        return Pair(newWidth, newHeight)
    }

    /**
     * Turns a picked image or PDF into a poster in base64, or says why it can not be used.
     *
     * An image already within the size limit is kept exactly as it is. Anything else (a bigger image, or a PDF,
     * which uses its first page) is shrunk once, to at most 1080 x 1920 as a JPEG. If it is still too big,
     * POSTER_TOO_BIG is given.
     *
     * @param context Context used to open the picked file.
     * @param uri Location of the picked image or PDF.
     * @param alternativeText Text that describes the poster for people who can not see it.
     * @return The poster, or the message to show if it can not be used.
     */
    fun posterFromUri(context: Context, uri: Uri, alternativeText: String = ""): PosterResult {
        val mimeType = context.contentResolver.getType(uri)
        var isPdf = false
        if (mimeType == "application/pdf") {
            isPdf = true
        }

        // An image within the limit is kept as it is, no shrinking
        if (!isPdf) {
            val size = readFileSize(context, uri)
            if (size in 1..MAXIMUM_POSTER_BYTES) {
                val original = readBytes(context, uri)
                if (original != null && original.size <= MAXIMUM_POSTER_BYTES) {
                    val image = Base64.encodeToString(original, Base64.NO_WRAP)
                    return PosterResult(PosterUpload(image, alternativeText), null)
                }
            }
        }

        // Too big or a PDF: read it already shrunk to the largest poster size
        val bitmap = try {
            if (isPdf) {
                readPdfFirstPage(context, uri)
            } else {
                readScaledBitmap(context, uri)
            }
        } catch (e: OutOfMemoryError) {
            print("Error: $e")
            return PosterResult(null, POSTER_TOO_BIG)
        }
        if (bitmap == null) {
            return PosterResult(null, "Could not read this file. Choose another poster.")
        }

        // Save the shrunk poster once, if it is still too big give the error
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, SHRINK_QUALITY, output)
        val bytes = output.toByteArray()
        if (bytes.size > MAXIMUM_POSTER_BYTES) {
            return PosterResult(null, POSTER_TOO_BIG)
        }
        val image = Base64.encodeToString(bytes, Base64.NO_WRAP) //base 64 default setting, the encoder breaks the text into lines of 76 characters with a \n, so use no wrap to remove \n
        return PosterResult(PosterUpload(image, alternativeText), null)
    }

    /**
     * Reads the size of a picked file.
     *
     * @param context Context used to open the picked file.
     * @param uri Location of the picked file.
     * @return The size in bytes, or -1 if the phone does not say.
     */
    private fun readFileSize(context: Context, uri: Uri): Long {
        var size = -1L
        val cursor = context.contentResolver.query(uri, null, null, null, null)
        if (cursor != null) {
            if (cursor.moveToFirst()) {
                val sizeColumn = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) {
                    size = cursor.getLong(sizeColumn)
                }
            }
            cursor.close()
        }
        return size
    }

    /**
     * Reads a picked file as it is.
     *
     * @param context Context used to open the picked file.
     * @param uri Location of the picked file.
     * @return The file's bytes, or null if it can not be read.
     */
    private fun readBytes(context: Context, uri: Uri): ByteArray? {
        try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return null
            val bytes = inputStream.readBytes()
            inputStream.close()
            return bytes
        } catch (e: Exception) {
            print("Error: $e")
            return null
        }
    }

    /**
     * Reads a picked file (EPF or attachment) and turns it into base64, or says why it can not be used.
     *
     * @param context Context used to open the picked file.
     * @param uri Location of the picked file.
     * @param kind Whether the file is the EPF or an attachment.
     * @return The file, or the message to show if it is too large or can not be read.
     */
    fun fileFromUri(context: Context, uri: Uri, kind: FileKind): FileResult {
        val resolver = context.contentResolver
        var name = "file"                                               // if the phone does not say the file's name
        var size = -1L                                                  // -1, size is not known

        // Ask the phone for the file's name and size, without opening the file
        val cursor = resolver.query(uri, null, null, null, null)        // a small table of facts about the picked file
        if (cursor != null) {
            if (cursor.moveToFirst()) {                                 // go to its only row
                val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME) // e.g. "EPF_MusicFestival.pdf"
                val sizeColumn = cursor.getColumnIndex(OpenableColumns.SIZE)         // in bytes
                if (nameColumn >= 0) {                                  // -1 means this phone does not give it
                    val fileName = cursor.getString(nameColumn)
                    if (fileName != null) {
                        name = fileName
                    }
                }
                if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) {
                    size = cursor.getLong(sizeColumn)
                }
            }
            cursor.close()
        }

        // Refuse a file that is too large before reading it, so a huge file is never loaded into memory
        val tooLarge = "$name is too large (maximum ${MAXIMUM_FILE_BYTES / 1024} KB)"
        if (size > MAXIMUM_FILE_BYTES) {
            return FileResult(null, tooLarge)
        }

        // Read the whole file
        var bytes: ByteArray? = null
        try {
            val inputStream = resolver.openInputStream(uri)
            if (inputStream != null) {
                bytes = inputStream.readBytes()
                inputStream.close()
            }
        } catch (e: Exception) {
            print("Error: $e")
            bytes = null
        }
        if (bytes == null) {
            return FileResult(null, "Could not read $name")
        }

        // Check the size again, in case the phone did not say it before
        if (bytes.size > MAXIMUM_FILE_BYTES) {
            return FileResult(null, tooLarge)
        }

        // The file's type, e.g. application/pdf, so it can be opened the right way later
        var mimeType = resolver.getType(uri)
        if (mimeType == null) {
            mimeType = "application/octet-stream"                       // "some file", when the type is not known
        }

        // Turn it into base64 text to save in Firestore, kept exactly as it was picked
        val data = Base64.encodeToString(bytes, Base64.NO_WRAP)
        return FileResult(FileUpload(kind, name, mimeType, data), null)
    }

    /**
     * Turns base64 text back into a picture.
     *
     * @param text The picture as base64 text.
     * @return The picture, or null if the text is not a valid picture.
     */
    fun decodeBase64Image(text: String): ImageBitmap? {
        try {
            val bytes = Base64.decode(text, Base64.DEFAULT)
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            return bitmap.asImageBitmap()
        } catch (e: IllegalArgumentException) {
            print("Error: $e")
            return null
        }
    }

    /**
     * Draws the first page of a PDF as a picture, on a white background, for a PDF poster.
     *
     * @param context Context used to open the PDF.
     * @param uri Location of the PDF.
     * @return The first page scaled to fit the poster size, or null if it can not be read.
     */
    private fun readPdfFirstPage(context: Context, uri: Uri): Bitmap? {
        try {
            // Open the PDF. PdfRenderer needs a file descriptor (direct access to the file), not a stream
            val fileDescriptor = context.contentResolver.openFileDescriptor(uri, "r") ?: return null
            val renderer = PdfRenderer(fileDescriptor)          // reads the PDF and can draw its pages
            if (renderer.pageCount == 0) {
                renderer.close()                                // an empty PDF has nothing to use, close it and stop
                fileDescriptor.close()
                return null
            }

            // Work out the poster size from the first page, keeping its shape
            // A PDF is drawn fresh at any size
            val page = renderer.openPage(0)                     // first page, pages start at 0
            val widthScale = MAXIMUM_POSTER_WIDTH.toDouble() / page.width     // how much to scale to fit the width
            val heightScale = MAXIMUM_POSTER_HEIGHT.toDouble() / page.height  // how much to scale to fit the height
            var scale = widthScale
            if (heightScale < scale) {
                scale = heightScale                             // use the smaller one, so the whole page fits in both
            }
            var width = (page.width * scale).toInt()
            var height = (page.height * scale).toInt()
            if (width < 1) {
                width = 1                                       // a very small page still needs at least 1 pixel
            }
            if (height < 1) {
                height = 1
            }

            // Draw the page onto a blank picture of that size
            val bitmap = createBitmap(width, height)            // a new picture, every pixel starts transparent
            bitmap.eraseColor(android.graphics.Color.WHITE)     // fill it white, PDF pages have no background and JPEG turns transparent into black
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) // draw the page on top, scaled to fill the picture, as it looks on screen

            page.close()
            renderer.close()
            fileDescriptor.close()
            return bitmap
        } catch (e: Exception) {
            print("Error: $e")
            return null
        }
    }

    /**
     * Decodes a picked image straight to the poster size, so the full-size picture is never held in memory.
     *
     * A large photo can take far more memory decoded than its file size suggests, which can crash the app.
     * On Android 9 and newer the decoder is told the target size before it decodes. Older phones first read
     * only the image's size, then read a smaller copy and scale it to the poster size.
     *
     * @param context Context used to open the image.
     * @param uri Location of the image.
     * @return The image at the poster size, or null if it can not be read.
     */
    private fun readScaledBitmap(context: Context, uri: Uri): Bitmap? {
        try {
            // Android 9 and newer: decode straight to the poster size
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {           // ImageDecoder only exists on Android 9 and newer
                val source = ImageDecoder.createSource(context.contentResolver, uri) // where to read the picked image from

                // The block runs after the image's size is known but before the picture is read
                return ImageDecoder.decodeBitmap(source) { decoder, imageInfo, _ ->
                    val newSize = scaledSize(imageInfo.size.width, imageInfo.size.height) // poster size, keeping the image's shape
                    decoder.setTargetSize(newSize.first, newSize.second) // read it straight at that size, so the full-size picture is never in memory
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE                   // keep it in normal memory, so it can be saved as a JPEG  afterward
                }
            }

            // Android 8 and older: read only the size first
            val resolver = context.contentResolver
            val sizeOptions = BitmapFactory.Options()
            sizeOptions.inJustDecodeBounds = true                       // only read the width and height, not the picture
            val sizeStream = resolver.openInputStream(uri) ?: return null // open the picked file, stop if it can not be opened
            BitmapFactory.decodeStream(sizeStream, null, sizeOptions)   // fills in outWidth and outHeight
            sizeStream.close()

            // Work out the poster size, keeping the image's shape
            val newSize = scaledSize(sizeOptions.outWidth, sizeOptions.outHeight)
            val width = newSize.first
            val height = newSize.second
            if (width == 0) {
                return null // not an image, or its size could not be read
            }

            // Pick how much to skip when reading add the power of 2 (1,2,4,8,16)
            // The skip is pick when the result is just larger than the width but never smaller
            // e.g. a 4000 wide photo with a 1080 wide poster:
            //   1 -> 4000 / 2 = 2000, still at least 1080, so double to 2
            //   2 -> 4000 / 4 = 1000, under 1080, so stop at 2
            //   a 2000 wide copy is read (a quarter of the memory), then scaled to exactly 1080
            var sampleSize = 1
            while (sizeOptions.outWidth / (sampleSize * 2) >= width) {
                sampleSize *= 2
            }
            val readOptions = BitmapFactory.Options()
            readOptions.inSampleSize = sampleSize                       // read a smaller copy, so less memory is used

            // Read the smaller copy of the picture
            val imageStream = resolver.openInputStream(uri) ?: return null // open the file again, the first read used it up
            val bitmap = BitmapFactory.decodeStream(imageStream, null, readOptions)
            imageStream.close()
            if (bitmap == null) {
                return null                                             // the picture could not be read
            }

            // The copy is close to the poster size, scale it to the exact size
            return bitmap.scale(width, height)
        } catch (e: Exception) {
            print("Error: $e")
            return null
        }
    }
}
