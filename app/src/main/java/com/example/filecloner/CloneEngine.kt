package com.example.filecloner

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class SourceFile(
    val file: File,
    val displayName: String,
    val mime: String,
    val size: Long,
)

/**
 * Copies are "virtual": nothing is duplicated on disk until it is needed.
 * - ZIP export streams the single source file into the archive once per copy.
 * - Per-file download/upload writes just that one copy.
 * So 500 copies of a large file never needs 500x the storage.
 */
object CloneEngine {
    const val MAX_COPIES = 500

    fun sanitize(raw: String): String =
        raw.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_").trim().trim('.').ifBlank { "file" }

    fun importSource(ctx: Context, uri: Uri): SourceFile {
        val cr = ctx.contentResolver
        var name = "file"
        cr.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (i >= 0) c.getString(i)?.let { name = it }
            }
        }
        name = sanitize(name)
        val mime = cr.getType(uri) ?: "application/octet-stream"
        val dir = File(ctx.filesDir, "source").apply { deleteRecursively(); mkdirs() }
        val dest = File(dir, name)
        val input = cr.openInputStream(uri) ?: throw IOException("Couldn't open that file")
        try {
            input.use { i -> dest.outputStream().use { o -> i.copyTo(o) } }
        } catch (e: IOException) {
            dest.delete()
            throw IOException("Couldn't import the file. Is there enough free storage?")
        }
        return SourceFile(dest, name, mime, dest.length())
    }

    fun namesFor(src: SourceFile, count: Int, prefix: String): List<String> {
        val ext = src.displayName.substringAfterLast('.', "")
        val base = sanitize(prefix.ifBlank { src.displayName.substringBeforeLast('.') })
        val width = maxOf(3, count.toString().length)
        return (1..count).map { n ->
            val num = n.toString().padStart(width, '0')
            if (ext.isEmpty()) "${base}_$num" else "${base}_$num.$ext"
        }
    }

    fun zipName(src: SourceFile): String =
        sanitize(src.displayName.substringBeforeLast('.')) + "_clones.zip"

    fun writeZip(src: SourceFile, names: List<String>, out: OutputStream, onProgress: (Float) -> Unit) {
        ZipOutputStream(BufferedOutputStream(out, 64 * 1024)).use { zip ->
            zip.setLevel(Deflater.BEST_SPEED)
            names.forEachIndexed { i, name ->
                zip.putNextEntry(ZipEntry(name))
                src.file.inputStream().use { it.copyTo(zip, 64 * 1024) }
                zip.closeEntry()
                onProgress((i + 1f) / names.size)
            }
        }
    }

    fun cacheDir(ctx: Context): File = File(ctx.cacheDir, "clones").apply { mkdirs() }

    fun clearCache(ctx: Context) {
        File(ctx.cacheDir, "clones").deleteRecursively()
    }

    fun materialize(ctx: Context, src: SourceFile, name: String): File {
        val f = File(cacheDir(ctx), name)
        if (!f.exists() || f.length() != src.size) src.file.copyTo(f, overwrite = true)
        return f
    }

    fun uriFor(ctx: Context, file: File): Uri =
        FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", file)
}
