package bilboka.core.report

import bilboka.core.book.domain.BookEntry
import bilboka.core.book.domain.EntryType
import bilboka.core.book.domain.sort
import bilboka.core.trips.TripSummary
import org.springframework.stereotype.Service
import org.thymeleaf.TemplateEngine
import org.thymeleaf.context.Context
import org.thymeleaf.templatemode.TemplateMode
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver
import org.xhtmlrenderer.pdf.ITextRenderer
import java.io.ByteArrayOutputStream
import java.text.NumberFormat
import java.time.format.DateTimeFormatter.ofPattern
import java.util.Locale
import kotlin.text.Charsets.UTF_8


@Service
class ReportGenerator {
    companion object {
        const val TEMPLATE_NAME = "report_template"
        const val TRIP_TEMPLATE_NAME = "trip_report_template"
    }

    fun generateReport(header: String, entries: List<BookEntry>): ByteArray {
        return generatePdfFromHtml(parseThymeleafTemplate(TEMPLATE_NAME, reportContext(header).apply {
            setVariable("entries", entries.sort().map { it.toReportEntry() })
        }))
    }

    fun generateTripReport(header: String, trips: List<TripSummary>): ByteArray {
        return generatePdfFromHtml(parseThymeleafTemplate(TRIP_TEMPLATE_NAME, reportContext(header).apply {
            setVariable("trips", trips.sortedBy { it.start }.map { it.toReportEntry() })
        }))
    }

    private fun reportContext(header: String) = Context().apply {
        setVariable("header", header)
        setVariable("logo", "classpath:logo/logo.png")
    }

    private fun parseThymeleafTemplate(templateName: String, context: Context): String {
        val templateEngine = TemplateEngine()
        ClassLoaderTemplateResolver().apply {
            suffix = ".html"
            templateMode = TemplateMode.HTML
            characterEncoding = UTF_8.name()
        }.let {
            templateEngine.setTemplateResolver(it)
        }

        return templateEngine.process(templateName, context)
    }

    private fun generatePdfFromHtml(html: String): ByteArray {
        ByteArrayOutputStream().use {
            ITextRenderer().apply {
                setDocumentFromString(html)
                layout()
                createPDF(it)
            }
            return it.toByteArray()
        }
    }
}

fun BookEntry.toReportEntry(): ReportEntry {
    return ReportEntry(
        date = dateTime?.format(ofPattern("dd.MM.yyyy")) ?: "(ukjent)",
        odometer = odometer?.toString() ?: "(ukjent)",
        type = findType(),
        liters = amount?.toString() ?: "-",
        costNOK = costNOK?.toString() ?: "-",
        isFullTank = isFullTank?.let { if (it) "Ja" else "Nei" } ?: "-",
        comment = comment ?: ""
    )
}

fun TripSummary.toReportEntry(): TripReportEntry {
    return TripReportEntry(
        name = name,
        startDate = start.format(ofPattern("dd.MM.yyyy")),
        endDate = end?.format(ofPattern("dd.MM.yyyy")) ?: "(pågår)",
        distance = distanceInKilometers?.toString() ?: "-",
        liters = liters.formatOrDash(decimals = 1),
        litersPer10Km = litersPer10Km.formatOrDash(decimals = 2),
        fuelCostNOK = fuelCostNOK.formatOrDash(decimals = 0)
    )
}

private fun Double?.formatOrDash(decimals: Int): String {
    return this?.let {
        NumberFormat.getInstance(Locale.GERMANY).apply { maximumFractionDigits = decimals }.format(it)
    } ?: "-"
}

fun BookEntry.findType(): String {
    return when (type) {
        EntryType.MAINTENANCE -> maintenanceItem?.item ?: "Udefinert vedlikehold"
        EntryType.EVENT -> event?.name ?: "Udefinert hendelse"
        EntryType.BASIC -> "-"
        else -> type.name
    }
}

class TripReportEntry(
    val name: String,
    val startDate: String,
    val endDate: String,
    val distance: String,
    val liters: String,
    val litersPer10Km: String,
    val fuelCostNOK: String
)

class ReportEntry(
    val date: String,
    val odometer: String,
    val type: String,
    val liters: String,
    val costNOK: String,
    val isFullTank: String,
    val comment: String
)
