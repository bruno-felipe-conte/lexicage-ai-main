package com.example.data

import android.content.Context
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.concurrent.atomic.AtomicBoolean

sealed class PdfExtractionResult {
    data class Success(val text: String, val pagesRead: Int) : PdfExtractionResult()
    data class Error(val userMessage: String) : PdfExtractionResult()
}

/**
 * Extrator nativo de texto de arquivos .pdf on-device usando com.tom-roush:pdfbox-android:2.0.27.0 (ADR-0009).
 * Mitigações STRIDE (DoS/OOM):
 * - Limite rígido de 10 MB na leitura do InputStream.
 * - Limite rígido de 100 páginas no PDFTextStripper.
 * - Fechamento garantido via try/finally.
 */
object PdfTextExtractor {
    const val MAX_PDF_BYTES = 10 * 1024 * 1024 // 10 MB
    const val MAX_PDF_PAGES = 100
    private val initialized = AtomicBoolean(false)

    fun ensureInitialized(context: Context?) {
        if (context != null && initialized.compareAndSet(false, true)) {
            runCatching { PDFBoxResourceLoader.init(context.applicationContext) }
        }
    }

    fun isPdfHeader(bytes: ByteArray): Boolean {
        return bytes.size >= 5 &&
            bytes[0] == '%'.code.toByte() &&
            bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'D'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[4] == '-'.code.toByte()
    }

    fun readBoundedBytes(inputStream: InputStream, maxBytes: Int = MAX_PDF_BYTES): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = inputStream.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                return null
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    fun extractTextFromBytes(
        bytes: ByteArray,
        context: Context? = null,
        maxPages: Int = MAX_PDF_PAGES
    ): PdfExtractionResult {
        if (bytes.isEmpty()) {
            return PdfExtractionResult.Error("Arquivo PDF vazio.")
        }
        if (bytes.size > MAX_PDF_BYTES) {
            return PdfExtractionResult.Error("Arquivo PDF excede o limite de 10 MB.")
        }
        if (!isPdfHeader(bytes)) {
            return PdfExtractionResult.Error("Assinatura PDF inválida.")
        }
        ensureInitialized(context)
        return runCatching {
            PDDocument.load(ByteArrayInputStream(bytes)).use { document ->
                if (document.isEncrypted) {
                    return@runCatching PdfExtractionResult.Error("PDF protegido por senha não suportado.")
                }
                val totalPages = document.numberOfPages.coerceAtLeast(0)
                if (totalPages == 0) {
                    return@runCatching PdfExtractionResult.Error("PDF não contém páginas legíveis.")
                }
                val pagesToRead = totalPages.coerceAtMost(maxPages)
                val stripper = PDFTextStripper().apply {
                    startPage = 1
                    endPage = pagesToRead
                    sortByPosition = true
                }
                val extracted = stripper.getText(document).orEmpty().trim()
                if (extracted.isBlank()) {
                    PdfExtractionResult.Error("PDF escaneado ou sem texto selecionável. Use texto copiável ou cole o trecho.")
                } else {
                    PdfExtractionResult.Success(text = extracted, pagesRead = pagesToRead)
                }
            }
        }.getOrElse { e ->
            AppErrorReporter.report(
                domain = ErrorDomain.STORAGE_SECURITY,
                code = "ERR-PDF-EXTRACT",
                operation = "PdfTextExtractor.extractTextFromBytes",
                throwable = e,
                userMessage = "Não foi possível ler o PDF (${e.message ?: "formato inválido"}).",
                metadata = mapOf("bytesSize" to bytes.size.toString())
            )
            PdfExtractionResult.Error("Não foi possível ler o PDF: ${e.message ?: "formato inválido"}")
        }
    }
}
