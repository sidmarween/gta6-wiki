package de.marween.gta6wiki

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/** Eigene Screenshots pro Eintrag – liegen nur im App-Speicher auf dem Handy. */
object Shots {

    private fun dir(ctx: Context, id: String): File {
        val safe = id.replace(Regex("[^A-Za-z0-9_]"), "_")
        return File(File(ctx.filesDir, "shots"), safe)
    }

    fun list(ctx: Context, id: String): List<File> =
        dir(ctx, id).listFiles()?.filter { it.name.endsWith(".jpg") }?.sortedBy { it.name } ?: emptyList()

    fun count(ctx: Context, id: String): Int = list(ctx, id).size

    /** Bild aus der Galerie übernehmen (verkleinert auf max. 1920 px). */
    fun import(ctx: Context, id: String, uri: Uri, maxPx: Int = 1920): Boolean {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0) return false
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxPx) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = ctx.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return false
        val d = dir(ctx, id)
        d.mkdirs()
        val f = File(d, "${System.currentTimeMillis()}.jpg")
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        bmp.recycle()
        return true
    }

    /** Kleines Vorschaubild laden */
    fun thumb(f: File, maxPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxPx) sample *= 2
        return BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    fun deleteAll(ctx: Context, id: String) {
        dir(ctx, id).deleteRecursively()
    }
}
