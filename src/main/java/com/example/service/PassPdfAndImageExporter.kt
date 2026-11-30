package com.example.service

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.local.EventConfigEntity
import com.example.data.local.PassEntity
import com.example.data.local.StudentEntity
import com.example.pass.PassDesignSpec
import com.example.pass.PassGuidelinesSpec
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

enum class PassPageSide {
    PASS,
    GUIDELINES,
    SEPARATE_GUIDELINES_SHEET
}

data class DuplexPassPageSpec(
    val pageNumber: Int,
    val student: StudentEntity,
    val pass: PassEntity,
    val side: PassPageSide,
    val widthPx: Int,
    val heightPx: Int
)

object PassPdfAndImageExporter {
    const val PRINT_SCALE = PassTemplateRenderer.PRINT_SCALE

    fun renderPassBitmap(
        context: Context,
        student: StudentEntity,
        pass: PassEntity,
        config: EventConfigEntity?,
        spec: PassDesignSpec = PassTemplateRenderer.resolveSpec(config),
        guidelines: PassGuidelinesSpec = PassTemplateRenderer.resolveGuidelines(config)
    ): Bitmap = renderPassFrontBitmap(context, student, pass, config, spec, guidelines)

    fun renderPassFrontBitmap(
        context: Context,
        student: StudentEntity,
        pass: PassEntity,
        config: EventConfigEntity?,
        spec: PassDesignSpec = PassTemplateRenderer.resolveSpec(config),
        guidelines: PassGuidelinesSpec = PassTemplateRenderer.resolveGuidelines(config)
    ): Bitmap = PassTemplateRenderer.renderPassFrontBitmap(context, student, pass, config, spec, guidelines)

    fun renderPassBackBitmap(
        context: Context,
        pass: PassEntity,
        config: EventConfigEntity?,
        spec: PassDesignSpec = PassTemplateRenderer.resolveSpec(config),
        guidelines: PassGuidelinesSpec = PassTemplateRenderer.resolveGuidelines(config)
    ): Bitmap = PassTemplateRenderer.renderPassBackBitmap(context, pass, config, spec, guidelines)

    fun auditPassLayout(
        context: Context,
        student: StudentEntity,
        pass: PassEntity,
        config: EventConfigEntity?,
        spec: PassDesignSpec = PassTemplateRenderer.resolveSpec(config),
        guidelines: PassGuidelinesSpec = PassTemplateRenderer.resolveGuidelines(config)
    ): PassLayoutAudit = PassTemplateRenderer.auditPassLayout(context, student, pass, config, spec, guidelines)

    fun exportPassPng(
        context: Context,
        student: StudentEntity,
        pass: PassEntity,
        config: EventConfigEntity?,
        isBack: Boolean = false
    ): File {
        val dir = File(context.cacheDir, "exported_passes").apply { mkdirs() }
        val safeCode = pass.passCode.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val sideSuffix = if (isBack) "BACK" else "PASS"
        val outFile = File(dir, "${safeCode}_${sideSuffix}.png")
        val bmp = if (isBack) {
            renderPassBackBitmap(context, pass, config)
        } else {
            renderPassFrontBitmap(context, student, pass, config)
        }
        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        return outFile
    }

    fun buildDuplexPdfPagePlan(
        items: List<Pair<StudentEntity, PassEntity>>,
        config: EventConfigEntity? = null
    ): List<DuplexPassPageSpec> {
        val spec = PassTemplateRenderer.resolveSpec(config)
        val guidelines = PassTemplateRenderer.resolveGuidelines(config)
        val (logicalW, logicalH) = spec.sizePreset.logicalSize(spec.orientation)
        val wPx = (logicalW * PRINT_SCALE).toInt().coerceAtLeast(300)
        val hPx = (logicalH * PRINT_SCALE).toInt().coerceAtLeast(300)

        val pages = ArrayList<DuplexPassPageSpec>(items.size * 2 + 1)
        var pageNum = 1
        items.forEach { (student, pass) ->
            pages += DuplexPassPageSpec(
                pageNumber = pageNum++,
                student = student,
                pass = pass,
                side = PassPageSide.PASS,
                widthPx = wPx,
                heightPx = hPx
            )
            if (guidelines.showOnBack) {
                pages += DuplexPassPageSpec(
                    pageNumber = pageNum++,
                    student = student,
                    pass = pass,
                    side = PassPageSide.GUIDELINES,
                    widthPx = wPx,
                    heightPx = hPx
                )
            }
        }
        if (guidelines.separatePdfPage && items.isNotEmpty() && guidelines.items.any { it.text.isNotBlank() }) {
            val (firstStudent, firstPass) = items.first()
            pages += DuplexPassPageSpec(
                pageNumber = pageNum,
                student = firstStudent,
                pass = firstPass,
                side = PassPageSide.SEPARATE_GUIDELINES_SHEET,
                widthPx = 595,
                heightPx = 842
            )
        }
        return pages
    }

    fun exportPassesPdf(
        context: Context,
        items: List<Pair<StudentEntity, PassEntity>>,
        config: EventConfigEntity?,
        fileNamePrefix: String
    ): File {
        val dir = File(context.cacheDir, "exported_passes").apply { mkdirs() }
        val outFile = File(dir, "$fileNamePrefix.pdf")
        val spec = PassTemplateRenderer.resolveSpec(config)
        val guidelines = PassTemplateRenderer.resolveGuidelines(config)
        val plan = buildDuplexPdfPagePlan(items, config)
        require(plan.isNotEmpty()) { "No passes available to export to PDF." }
        val pdf = PdfDocument()
        try {
            plan.forEach { pageSpec ->
                val pageInfo = PdfDocument.PageInfo.Builder(pageSpec.widthPx, pageSpec.heightPx, pageSpec.pageNumber).create()
                val page = pdf.startPage(pageInfo)
                when (pageSpec.side) {
                    PassPageSide.PASS -> {
                        page.canvas.save()
                        page.canvas.scale(PRINT_SCALE, PRINT_SCALE)
                        PassTemplateRenderer.drawPassFrontToCanvas(
                            page.canvas,
                            context,
                            pageSpec.student,
                            pageSpec.pass,
                            config,
                            spec,
                            guidelines,
                            null
                        )
                        page.canvas.restore()
                    }
                    PassPageSide.GUIDELINES -> {
                        page.canvas.save()
                        page.canvas.scale(PRINT_SCALE, PRINT_SCALE)
                        PassTemplateRenderer.drawPassBackToCanvas(
                            page.canvas,
                            context,
                            pageSpec.pass,
                            config,
                            spec,
                            guidelines,
                            null
                        )
                        page.canvas.restore()
                    }
                    PassPageSide.SEPARATE_GUIDELINES_SHEET -> {
                        PassTemplateRenderer.drawSeparateGuidelinesPageToCanvas(
                            page.canvas,
                            context,
                            config,
                            guidelines,
                            spec
                        )
                    }
                }
                pdf.finishPage(page)
            }
            FileOutputStream(outFile).use { fos ->
                pdf.writeTo(fos)
            }
        } finally {
            pdf.close()
        }
        return outFile
    }

    fun printPasses(
        context: Context,
        items: List<Pair<StudentEntity, PassEntity>>,
        config: EventConfigEntity?,
        jobName: String = "GatherDesk Event Passes"
    ): Result<Unit> = runCatching {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: throw IllegalStateException("System Print Service is not available on this device.")
        val pdfFile = exportPassesPdf(
            context = context,
            items = items,
            config = config,
            fileNamePrefix = "print_job_${System.currentTimeMillis()}"
        )
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onWriteCancelled()
                    return
                }
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }

    fun getFileUri(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun buildShareFileIntent(context: Context, file: File, mimeType: String, subject: String): Intent {
        val uri = getFileUri(context, file)
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}

