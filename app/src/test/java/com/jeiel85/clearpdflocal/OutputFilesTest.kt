package com.jeiel85.clearpdflocal

import com.jeiel85.clearpdflocal.data.manager.OutputFiles
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class OutputFilesTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `sanitize strips path separators so the name cannot escape the directory`() {
        assertEquals("_.._evil", OutputFiles.sanitizeBaseName("/../evil"))
        assertEquals("a_b_c", OutputFiles.sanitizeBaseName("a/b\\c"))
        assertEquals("report", OutputFiles.sanitizeBaseName("report.PDF"))
        assertEquals("hidden", OutputFiles.sanitizeBaseName("..hidden"))
    }

    @Test
    fun `sanitize falls back to a default for blank names`() {
        assertEquals("document", OutputFiles.sanitizeBaseName("   "))
        assertEquals("document", OutputFiles.sanitizeBaseName(".pdf"))
    }

    @Test
    fun `resolve never returns an existing file`() {
        val dir = tmp.root
        assertEquals("Report.pdf", OutputFiles.resolve(dir, "Report").name)

        val original = tmp.newFile("Report.pdf").apply { writeText("user's existing document") }
        val second = OutputFiles.resolve(dir, "Report.pdf")
        assertEquals("Report (1).pdf", second.name)
        assertEquals(dir, second.parentFile)

        tmp.newFile("Report (1).pdf")
        assertEquals("Report (2).pdf", OutputFiles.resolve(dir, "Report").name)
        assertEquals("user's existing document", original.readText())
    }

    @Test
    fun `resolve keeps the file directly inside the target directory`() {
        val resolved = OutputFiles.resolve(tmp.root, "../../outside")
        assertEquals(tmp.root.canonicalFile, resolved.canonicalFile.parentFile)
    }

    @Test
    fun `writeAtomically publishes the full content and leaves no temp file`() {
        val target = tmp.root.resolve("out.pdf")
        val bytes = ByteArray(10_000) { it.toByte() }
        OutputFiles.writeAtomically(target) { it.write(bytes) }

        assertArrayEquals(bytes, target.readBytes())
        assertFalse(tmp.root.resolve("out.pdf.part").exists())
    }

    @Test
    fun `writeAtomically leaves nothing behind when the writer fails midway`() {
        val target = tmp.root.resolve("out.pdf")
        try {
            OutputFiles.writeAtomically(target) {
                it.write(ByteArray(100))
                throw IOException("disk full")
            }
            fail("expected the writer's exception to propagate")
        } catch (e: IOException) {
            assertEquals("disk full", e.message)
        }
        assertFalse("no truncated PDF may be left", target.exists())
        assertFalse(tmp.root.resolve("out.pdf.part").exists())
        assertTrue(tmp.root.listFiles()!!.isEmpty())
    }
}
