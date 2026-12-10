package com.garmentiva.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import java.io.File
import java.util.UUID

object LabelImage {
    /** Decode in bounds first; never import unbounded original images or EXIF metadata. */
    fun import(context: Context, uri: Uri): File {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, options) }
        require(options.outWidth > 0 && options.outHeight > 0)
        var sample = 1
        while (maxOf(options.outWidth, options.outHeight) / sample > 1600) sample *= 2
        val bitmap = context.contentResolver.openInputStream(uri).use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("UNREADABLE")
        return write(context, bitmap).also { bitmap.recycle() }
    }
    private fun write(context: Context, bitmap: Bitmap): File {
        val folder = context.filesDir.resolve("labels").apply { mkdirs() }
        return File(folder, "${UUID.randomUUID()}.jpg").also { file -> file.outputStream().use { require(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it)) } }
    }
    fun transform(context: Context, file: File, rotate: Boolean): File {
        val bitmap = BitmapFactory.decodeFile(file.path) ?: error("UNREADABLE")
        val next = if (rotate) Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(90f) }, true)
        else { val width = (bitmap.width * .8).toInt().coerceAtLeast(1); val height = (bitmap.height * .8).toInt().coerceAtLeast(1); Bitmap.createBitmap(bitmap, (bitmap.width-width)/2, (bitmap.height-height)/2, width, height) }
        return write(context, next).also { if (next !== bitmap) next.recycle(); bitmap.recycle() }
    }
    /** Heuristic quality flags only: these are not recognition confidence scores. */
    fun poorLighting(file: File): Boolean {
        val bitmap = BitmapFactory.decodeFile(file.path) ?: return true
        var total = 0L; var count = 0
        for (y in 0 until bitmap.height step 16) for (x in 0 until bitmap.width step 16) { val p = bitmap.getPixel(x,y); total += ((p shr 16 and 255) + (p shr 8 and 255) + (p and 255))/3; count++ }
        bitmap.recycle()
        val mean = total.toDouble()/count.coerceAtLeast(1)
        return mean < 45 || mean > 235
    }
}
