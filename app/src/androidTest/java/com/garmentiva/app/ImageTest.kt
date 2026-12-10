package com.garmentiva.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ImageTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun importedPhotosAreBoundedAndTransformsPersist() {
        val source = File(context.cacheDir, "qa-source.png")
        val bitmap = Bitmap.createBitmap(3200, 1600, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GRAY) }
        source.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }; bitmap.recycle()
        val imported = LabelImage.import(context, Uri.fromFile(source))
        val original = BitmapFactory.decodeFile(imported.path)
        assertTrue(original.width <= 1600 && original.height <= 1600)
        val rotatedFile = LabelImage.transform(context, imported, true)
        val rotated = BitmapFactory.decodeFile(rotatedFile.path)
        assertEquals(original.width, rotated.height); assertEquals(original.height, rotated.width)
        val croppedFile = LabelImage.transform(context, rotatedFile, false)
        val cropped = BitmapFactory.decodeFile(croppedFile.path)
        assertEquals((rotated.width * .8).toInt(), cropped.width)
        original.recycle(); rotated.recycle(); cropped.recycle()
        listOf(source, imported, rotatedFile, croppedFile).forEach { it.delete() }
    }
    @Test fun unreadableImageDoesNotBecomeCareInstructions() {
        val source = File(context.cacheDir, "qa-invalid.jpg").apply { writeText("not an image") }
        try { LabelImage.import(context, Uri.fromFile(source)); fail("Invalid image accepted") } catch (_: IllegalArgumentException) { }
        source.delete()
    }
    @Test fun darkImageReceivesLightingWarning() {
        val source = File(context.cacheDir, "qa-dark.png")
        val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLACK) }
        source.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }; bitmap.recycle()
        assertTrue(LabelImage.poorLighting(source)); source.delete()
    }
}
