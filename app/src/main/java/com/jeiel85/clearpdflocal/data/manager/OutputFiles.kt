package com.jeiel85.clearpdflocal.data.manager

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream

/**
 * Safe output-file handling for generated PDFs (merge / split / image-to-PDF / scan).
 *
 * - [resolve] turns the user-typed name into a file inside [dir] that never escapes it and never
 *   overwrites an existing document (a " (1)", " (2)" ... suffix is added instead).
 * - [writeAtomically] writes to a sibling temp file first and only moves it into place once the
 *   whole document was written, so a failed/interrupted write never leaves a truncated PDF.
 *
 * Pure java.io so it is covered by JVM unit tests.
 */
object OutputFiles {

    private const val PDF_EXT = ".pdf"
    private const val PART_SUFFIX = ".part"
    private const val DEFAULT_BASE = "document"
    private const val MAX_BASE_LENGTH = 120
    private val ILLEGAL_CHARS = Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]")

    /** Strips path separators and other characters that are invalid in a file name. */
    fun sanitizeBaseName(userInput: String): String {
        var base = userInput.trim()
        if (base.endsWith(PDF_EXT, ignoreCase = true)) base = base.dropLast(PDF_EXT.length)
        base = base.replace(ILLEGAL_CHARS, "_").trim().trimStart('.').trim()
        if (base.length > MAX_BASE_LENGTH) base = base.take(MAX_BASE_LENGTH).trim()
        return base.ifEmpty { DEFAULT_BASE }
    }

    /** Returns a not-yet-existing `<name>.pdf` (or `<name> (n).pdf`) file directly inside [dir]. */
    fun resolve(dir: File, userInput: String): File {
        val base = sanitizeBaseName(userInput)
        var candidate = File(dir, base + PDF_EXT)
        var n = 1
        while (candidate.exists() || File(dir, candidate.name + PART_SUFFIX).exists()) {
            candidate = File(dir, "$base ($n)$PDF_EXT")
            n++
        }
        return candidate
    }

    /**
     * Runs [write] against a temp file next to [target] and moves it to [target] only if [write]
     * returns normally. On any failure the temp file is removed and the exception propagates;
     * [target] is never left half-written.
     */
    fun writeAtomically(target: File, write: (OutputStream) -> Unit): File {
        val temp = File(target.parentFile, target.name + PART_SUFFIX)
        try {
            FileOutputStream(temp).use { out ->
                write(out)
                out.flush()
                out.fd.sync()
            }
            if (!temp.renameTo(target)) {
                // Some storage backends refuse rename; fall back to copy, cleaning up on failure.
                // Never touch a target that appeared meanwhile — it is not ours to replace/delete.
                if (target.exists()) throw IOException("${target.name} already exists")
                try {
                    temp.copyTo(target, overwrite = false)
                } catch (e: Exception) {
                    target.delete()
                    throw IOException("Could not move ${temp.name} to ${target.name}", e)
                }
                temp.delete()
            }
            return target
        } catch (t: Throwable) {
            temp.delete()
            throw t
        }
    }
}
