package app.buildlog.maintenance

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReport {
    /** Builds a simple maintenance report and returns a share intent for it. */
    fun build(ctx: Context, property: Property, tasks: List<MTask>, history: List<HistoryItem>): Intent {
        val fmt = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        val doc = PdfDocument()
        val body = Paint().apply { textSize = 11f }
        val head = Paint().apply { textSize = 14f; isFakeBoldText = true }
        val title = Paint().apply { textSize = 20f; isFakeBoldText = true }

        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNo).create())
        var canvas = page.canvas
        var y = 50f

        fun line(text: String, paint: Paint = body, gap: Float = 16f) {
            if (y > 800f) {
                doc.finishPage(page)
                pageNo++
                page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNo).create())
                canvas = page.canvas
                y = 50f
            }
            canvas.drawText(text.take(95), 40f, y, paint)
            y += gap
        }

        line("Maintenance report", title, 28f)
        line(property.name, head, 20f)
        if (property.address.isNotBlank()) line(property.address)
        line("Generated ${fmt.format(Date())}", body, 26f)

        line("Open tasks (${tasks.size})", head, 22f)
        if (tasks.isEmpty()) line("None")
        val now = System.currentTimeMillis()
        tasks.sortedBy { it.dueMillis }.forEach {
            val flag = if (it.dueMillis < now) "  [OVERDUE]" else ""
            line("- ${it.title}  (${it.category})  due ${fmt.format(Date(it.dueMillis))}$flag")
        }

        y += 10f
        line("Completed work log (last ${minOf(history.size, 100)})", head, 22f)
        if (history.isEmpty()) line("None")
        history.take(100).forEach {
            line("- ${fmt.format(Date(it.doneMillis))}  ${it.title}  (${it.category})")
        }

        doc.finishPage(page)

        val dir = File(ctx.cacheDir, "reports").apply { mkdirs() }
        val safe = property.name.replace(Regex("[^A-Za-z0-9_-]"), "_").take(40).ifBlank { "property" }
        val file = File(dir, "BuildLog-$safe.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()

        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Maintenance report - ${property.name}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
