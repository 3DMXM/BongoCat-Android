package com.gloscai.bongo_cat

import com.gloscai.bongo_cat.data.AssetExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipImportSecurityTest {
    @Test(expected = SecurityException::class)
    fun blocksZipSlipTraversal() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("../../evil.txt"))
            zos.write("malicious".toByteArray())
            zos.closeEntry()
        }
        val target = Files.createTempDirectory("bongocat_zip_sec").toFile()
        try {
            AssetExtractor.extractZipSafely(ByteArrayInputStream(baos.toByteArray()), target)
        } finally {
            target.deleteRecursively()
        }
    }

    @Test
    fun extractsValidModelArchiveCleanly() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("cat/cat.model3.json"))
            zos.write("{\"Version\":3}".toByteArray())
            zos.closeEntry()
        }
        val target = Files.createTempDirectory("bongocat_zip_ok").toFile()
        try {
            AssetExtractor.extractZipSafely(ByteArrayInputStream(baos.toByteArray()), target)
            val extracted = File(target, "cat/cat.model3.json")
            assertTrue(extracted.isFile)
            assertEquals("{\"Version\":3}", extracted.readText())
        } finally {
            target.deleteRecursively()
        }
    }
}
