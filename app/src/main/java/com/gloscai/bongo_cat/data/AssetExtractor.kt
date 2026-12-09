package com.gloscai.bongo_cat.data

import android.content.Context
import android.content.res.AssetManager
import com.gloscai.bongo_cat.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream

object AssetExtractor {
    private const val SENTINEL_FILE = ".assets_version"
    private const val MAX_ZIP_ENTRIES = 4096
    private const val MAX_ZIP_BYTES = 256L * 1024L * 1024L

    fun ensureExtracted(context: Context): File {
        val targetRoot = File(context.filesDir, "assets")
        val sentinel = File(targetRoot, SENTINEL_FILE)
        val expectedStamp = "${BuildConfig.VERSION_CODE}-${BuildConfig.VERSION_NAME}"
        if (sentinel.isFile && sentinel.readText().trim() == expectedStamp) {
            return targetRoot
        }
        targetRoot.mkdirs()
        copyAssetTree(context.assets, "models", File(targetRoot, "models"))
        copyAssetTree(context.assets, "locales", File(targetRoot, "locales"))
        copySingleAsset(context.assets, "LICENSE-MIT", File(targetRoot, "LICENSE-MIT"))
        copySingleAsset(context.assets, "logo.png", File(targetRoot, "logo.png"))
        sentinel.writeText(expectedStamp)
        return targetRoot
    }

    private fun copyAssetTree(assets: AssetManager, assetPath: String, destDir: File) {
        val children = assets.list(assetPath) ?: return
        if (children.isEmpty()) {
            copySingleAsset(assets, assetPath, destDir)
            return
        }
        destDir.mkdirs()
        for (child in children) {
            copyAssetTree(assets, "$assetPath/$child", File(destDir, child))
        }
    }

    private fun copySingleAsset(assets: AssetManager, assetPath: String, destFile: File) {
        destFile.parentFile?.mkdirs()
        assets.open(assetPath).use { input ->
            FileOutputStream(destFile).use { output ->
                input.copyTo(output)
            }
        }
    }

    @Throws(IOException::class)
    fun extractZipSafely(inputStream: InputStream, targetDir: File) {
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            throw IOException("Cannot create staging directory: ${targetDir.absolutePath}")
        }
        val canonicalRoot = targetDir.canonicalPath + File.separator
        var entryCount = 0
        var totalBytes = 0L
        val buffer = ByteArray(8192)

        ZipInputStream(inputStream.buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                entryCount++
                if (entryCount > MAX_ZIP_ENTRIES) {
                    throw IOException("Archive contains too many entries")
                }
                val resolved = File(targetDir, entry.name)
                val canonicalEntry = resolved.canonicalPath
                val isRootDir = resolved.canonicalPath == targetDir.canonicalPath
                if (!isRootDir && !canonicalEntry.startsWith(canonicalRoot)) {
                    throw SecurityException("Blocked unsafe ZIP entry path: ${entry.name}")
                }
                if (entry.isDirectory) {
                    resolved.mkdirs()
                } else {
                    resolved.parentFile?.mkdirs()
                    FileOutputStream(resolved).use { out ->
                        var read = zip.read(buffer)
                        while (read > 0) {
                            totalBytes += read
                            if (totalBytes > MAX_ZIP_BYTES) {
                                throw IOException("Archive exceeds maximum uncompressed size")
                            }
                            out.write(buffer, 0, read)
                            read = zip.read(buffer)
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
    }
}
