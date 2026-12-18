package dev.sagor.chrono.data.backup

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import dev.sagor.chrono.domain.calendar.CalendarMath
import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import dev.sagor.chrono.domain.model.CalendarEvent
import dev.sagor.chrono.domain.model.CalendarTask
import dev.sagor.chrono.domain.model.EventOccurrence
import dev.sagor.chrono.domain.model.SecondaryCalendarType
import dev.sagor.chrono.domain.model.WeekStartDay
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * 100% offline A4 PDF exporter built on Android's native PdfDocument API.
 */
object PdfCalendarExporter {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 34f

    fun exportMonthSchedulePdf(
        yearMonth: YearMonth,
        occurrences: List<EventOccurrence>,
        tasks: List<CalendarTask>,
        weekStartDay: WeekStartDay,
        is24Hour: Boolean,
        accentArgb: Int = 0xFF3949AB.toInt()
    ): ByteArray {
        val doc = PdfDocument()
        val monthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
        val itemDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())

        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, 255, 255, 255)
            textSize = 10.5f
        }
        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentArgb
            style = Paint.Style.FILL
        }
        val sectionTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(25, 30, 45)
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(35, 40, 52)
            textSize = 10.5f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 110, 130)
            textSize = 9.5f
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(220, 226, 238)
            strokeWidth = 1f
        }

        // Top banner
        canvas.drawRoundRect(MARGIN, 28f, PAGE_WIDTH - MARGIN, 92f, 14f, 14f, headerBgPaint)
        canvas.drawText("Chrono • ${yearMonth.format(monthFormatter)}", MARGIN + 16f, 56f, titlePaint)
        val firstDay = yearMonth.atDay(1)
        val lastDay = yearMonth.atEndOfMonth()
        val bnStart = SecondaryCalendarConverter.formatFull(firstDay, SecondaryCalendarType.BANGLA, asciiOnly = true)
        val hijriStart = SecondaryCalendarConverter.formatFull(firstDay, SecondaryCalendarType.HIJRI, asciiOnly = true)
        val hijriEnd = SecondaryCalendarConverter.formatFull(lastDay, SecondaryCalendarType.HIJRI, asciiOnly = true)
        canvas.drawText("Bangla: $bnStart   •   Hijri: $hijriStart – $hijriEnd", MARGIN + 16f, 76f, subtitlePaint)

        // Month grid (compact crisp table)
        val gridTop = 108f
        val cellWidth = (PAGE_WIDTH - MARGIN * 2) / 7f
        val cellHeight = 36f
        val weekdays = CalendarMath.orderedDaysOfWeek(weekStartDay)

        weekdays.forEachIndexed { idx, dow ->
            val x = MARGIN + idx * cellWidth + 6f
            canvas.drawText(
                dow.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(),
                x,
                gridTop + 12f,
                mutedPaint
            )
        }

        val cells = CalendarMath.buildMonthGrid(yearMonth, weekStartDay)
        val occByDate = occurrences.groupBy { it.occurrenceDate }
        val tasksByDate = tasks.groupBy { it.dueDate }
        val today = LocalDate.now()

        val cellBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(230, 234, 244)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val todayCirclePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentArgb
            style = Paint.Style.FILL
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        val gridBodyTop = gridTop + 20f
        for (week in 0 until 6) {
            for (col in 0 until 7) {
                val date = cells[week * 7 + col]
                val left = MARGIN + col * cellWidth
                val top = gridBodyTop + week * cellHeight
                canvas.drawRect(left, top, left + cellWidth, top + cellHeight, cellBorderPaint)

                val inMonth = date.month == yearMonth.month
                val isToday = date == today
                val dayText = date.dayOfMonth.toString()

                if (isToday) {
                    canvas.drawCircle(left + 15f, top + 14f, 9f, todayCirclePaint)
                    val whiteDayPaint = Paint(bodyPaint).apply {
                        color = Color.WHITE
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        textSize = 9.5f
                    }
                    canvas.drawText(dayText, left + 10.5f, top + 17.5f, whiteDayPaint)
                } else {
                    val dayPaint = Paint(bodyPaint).apply {
                        color = if (inMonth) Color.rgb(24, 28, 40) else Color.rgb(175, 182, 196)
                        textSize = 9.5f
                    }
                    canvas.drawText(dayText, left + 9f, top + 16f, dayPaint)
                }

                val dayOccs = occByDate[date].orEmpty()
                val dayTasks = tasksByDate[date].orEmpty()
                dayOccs.take(3).forEachIndexed { idx, occ ->
                    dotPaint.color = occ.categoryColorArgb.toInt()
                    canvas.drawCircle(left + 10f + idx * 7f, top + 28f, 2.3f, dotPaint)
                }
                if (dayTasks.isNotEmpty()) {
                    dotPaint.color = Color.rgb(0, 137, 123)
                    canvas.drawRect(left + 32f, top + 26f, left + 36f, top + 30f, dotPaint)
                }
            }
        }

        // Chronological Schedule Section
        var cursorY = gridBodyTop + 6 * cellHeight + 24f
        canvas.drawText(
            "Schedule (${occurrences.size} events, ${tasks.size} tasks)",
            MARGIN,
            cursorY,
            sectionTitlePaint
        )
        cursorY += 10f
        canvas.drawLine(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY, linePaint)
        cursorY += 16f

        fun ensureSpace(needed: Float) {
            if (cursorY + needed > PAGE_HEIGHT - 36f) {
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                cursorY = 44f
                canvas.drawText("Chrono • ${yearMonth.format(monthFormatter)} (cont.)", MARGIN, cursorY, sectionTitlePaint)
                cursorY += 18f
            }
        }

        val sortedOccs = occurrences.sortedWith(compareBy({ it.occurrenceDate }, { !it.isAllDay }, { it.startDateTime }))
        if (sortedOccs.isEmpty() && tasks.isEmpty()) {
            canvas.drawText("No events or tasks scheduled for this month.", MARGIN, cursorY, mutedPaint)
        } else {
            for (occ in sortedOccs) {
                ensureSpace(34f)
                dotPaint.color = occ.categoryColorArgb.toInt()
                canvas.drawCircle(MARGIN + 5f, cursorY - 3.5f, 4f, dotPaint)
                val timeStr = if (occ.isAllDay) "All day" else {
                    "${CalendarMath.formatTime(occ.startDateTime.toLocalTime(), is24Hour)} - " +
                        CalendarMath.formatTime(occ.endDateTime.toLocalTime(), is24Hour)
                }
                val dateStr = occ.occurrenceDate.format(itemDateFormatter)
                canvas.drawText("$dateStr • $timeStr", MARGIN + 16f, cursorY, mutedPaint)
                cursorY += 13f
                val title = if (occ.location.isNotBlank()) "${occ.title}  (${occ.location})" else occ.title
                canvas.drawText(title.take(78), MARGIN + 16f, cursorY, bodyPaint)
                cursorY += 16f
            }

            if (tasks.isNotEmpty()) {
                ensureSpace(28f)
                cursorY += 6f
                canvas.drawText("Tasks", MARGIN, cursorY, sectionTitlePaint)
                cursorY += 14f
                for (t in tasks.sortedBy { it.dueDate }) {
                    ensureSpace(22f)
                    val mark = if (t.isCompleted) "[✓]" else "[ ]"
                    val timePart = t.dueTime?.let { " • ${CalendarMath.formatTime(it, is24Hour)}" } ?: ""
                    canvas.drawText(
                        "$mark ${t.dueDate.format(itemDateFormatter)}$timePart — ${t.title.take(64)}",
                        MARGIN + 6f,
                        cursorY,
                        bodyPaint
                    )
                    cursorY += 16f
                }
            }
        }

        doc.finishPage(page)
        return ByteArrayOutputStream().use { out ->
            doc.writeTo(out)
            doc.close()
            out.toByteArray()
        }
    }

    fun exportSingleEventPdf(
        event: CalendarEvent,
        categoryName: String,
        occurrenceDate: LocalDate,
        is24Hour: Boolean,
        accentArgb: Int
    ): ByteArray {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
        val canvas: Canvas = page.canvas

        val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentArgb }
        val whiteTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 255, 255, 255)
            textSize = 11f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 110, 130)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 28, 40)
            textSize = 12.5f
        }

        canvas.drawRoundRect(MARGIN, 34f, PAGE_WIDTH - MARGIN, 112f, 16f, 16f, bannerPaint)
        canvas.drawText(categoryName.uppercase(), MARGIN + 18f, 60f, whiteSub)
        canvas.drawText(event.title.take(46), MARGIN + 18f, 88f, whiteTitle)

        var y = 148f
        val df = DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.getDefault())
        canvas.drawText("DATE & TIME", MARGIN, y, labelPaint)
        y += 18f
        val timeText = if (event.isAllDay) "All day" else {
            "${CalendarMath.formatTime(event.startTime, is24Hour)} – ${CalendarMath.formatTime(event.endTime, is24Hour)}"
        }
        canvas.drawText("${occurrenceDate.format(df)}  •  $timeText", MARGIN, y, valuePaint)
        y += 18f

        val bn = SecondaryCalendarConverter.formatFull(occurrenceDate, SecondaryCalendarType.BANGLA, asciiOnly = true)
        val hijri = SecondaryCalendarConverter.formatFull(occurrenceDate, SecondaryCalendarType.HIJRI, asciiOnly = true)
        canvas.drawText("Bangla: $bn   |   Hijri: $hijri", MARGIN, y, labelPaint)
        y += 28f

        if (event.location.isNotBlank()) {
            canvas.drawText("LOCATION", MARGIN, y, labelPaint)
            y += 18f
            canvas.drawText(event.location, MARGIN, y, valuePaint)
            y += 28f
        }

        if (event.description.isNotBlank()) {
            canvas.drawText("NOTES", MARGIN, y, labelPaint)
            y += 18f
            for (line in event.description.lines()) {
                if (y > PAGE_HEIGHT - 48f) break
                canvas.drawText(line.take(80), MARGIN, y, valuePaint)
                y += 17f
            }
        }

        doc.finishPage(page)
        return ByteArrayOutputStream().use { out ->
            doc.writeTo(out)
            doc.close()
            out.toByteArray()
        }
    }
}
