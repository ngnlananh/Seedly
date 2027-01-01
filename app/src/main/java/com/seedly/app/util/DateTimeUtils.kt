package com.seedly.app.util

import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * Tiện ích ngày giờ, múi giờ (java.time).
 *
 * Quy ước: thời điểm là [Instant], ngày trên lịch là [LocalDate].
 * "Cuối" ngày/tuần/tháng là nano giây cuối cùng (tính cả mốc đó).
 */
object DateTimeUtils {

    private val VIETNAMESE: Locale = Locale.forLanguageTag("vi-VN")
    private const val DATE = "dd/MM/yyyy"
    private const val TIME = "HH:mm"
    private const val DATE_TIME = "dd/MM/yyyy HH:mm"

    // "uuuu" + STRICT để từ chối ngày không tồn tại, ví dụ 31/02.
    private val dateParser = DateTimeFormatter.ofPattern("dd/MM/uuuu")
        .withResolverStyle(ResolverStyle.STRICT)

    // ---------- Đầu / cuối ngày, tuần, tháng ----------

    fun startOfDay(date: LocalDate, zone: ZoneId): ZonedDateTime = date.atStartOfDay(zone)

    fun endOfDay(date: LocalDate, zone: ZoneId): ZonedDateTime =
        startOfDay(date.plusDays(1), zone).minusNanos(1)

    fun startOfWeek(
        date: LocalDate,
        zone: ZoneId,
        firstDay: DayOfWeek = DayOfWeek.MONDAY
    ): ZonedDateTime = startOfDay(weekStartDate(date, firstDay), zone)

    fun endOfWeek(
        date: LocalDate,
        zone: ZoneId,
        firstDay: DayOfWeek = DayOfWeek.MONDAY
    ): ZonedDateTime = endOfDay(weekStartDate(date, firstDay).plusDays(6), zone)

    fun startOfMonth(date: LocalDate, zone: ZoneId): ZonedDateTime =
        startOfDay(date.withDayOfMonth(1), zone)

    fun endOfMonth(date: LocalDate, zone: ZoneId): ZonedDateTime =
        endOfDay(date.with(TemporalAdjusters.lastDayOfMonth()), zone)

    private fun weekStartDate(date: LocalDate, firstDay: DayOfWeek): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(firstDay))

    // ---------- So sánh ngày (theo múi giờ) ----------

    fun dateOf(instant: Instant, zone: ZoneId): LocalDate = instant.atZone(zone).toLocalDate()

    /* Âm nếu ngày của a trước b, 0 nếu cùng ngày, dương nếu sau. */
    fun compareDates(a: Instant, b: Instant, zone: ZoneId): Int =
        dateOf(a, zone).compareTo(dateOf(b, zone))

    fun isSameDay(a: Instant, b: Instant, zone: ZoneId): Boolean =
        compareDates(a, b, zone) == 0

    fun isSameWeek(
        a: Instant,
        b: Instant,
        zone: ZoneId,
        firstDay: DayOfWeek = DayOfWeek.MONDAY
    ): Boolean =
        weekStartDate(dateOf(a, zone), firstDay) == weekStartDate(dateOf(b, zone), firstDay)

    fun isSameMonth(a: Instant, b: Instant, zone: ZoneId): Boolean =
        dateOf(a, zone).withDayOfMonth(1) == dateOf(b, zone).withDayOfMonth(1)

    /* Số ngày trên lịch từ [from] đến [to] (âm nếu [to] ở trước). */
    fun daysBetween(from: Instant, to: Instant, zone: ZoneId): Long =
        ChronoUnit.DAYS.between(dateOf(from, zone), dateOf(to, zone))

    fun isToday(instant: Instant, clock: Clock = Clock.systemDefaultZone()): Boolean =
        daysBetween(clock.instant(), instant, clock.zone) == 0L

    // ---------- Đổi múi giờ ----------

    fun toZone(instant: Instant, zone: ZoneId): ZonedDateTime = instant.atZone(zone)

    /*
     * Đổi giờ địa phương ở [from] sang giờ địa phương ở [to].
     * Giờ bị bỏ qua do DST được đẩy tới; giờ bị lặp lấy lần xuất hiện đầu.
     */
    fun convertZone(dateTime: LocalDateTime, from: ZoneId, to: ZoneId): LocalDateTime =
        dateTime.atZone(from).withZoneSameInstant(to).toLocalDateTime()

    // ---------- Định dạng hiển thị ----------

    fun format(instant: Instant, zone: ZoneId, pattern: String): String =
        DateTimeFormatter.ofPattern(pattern, VIETNAMESE).format(instant.atZone(zone))

    fun formatDate(instant: Instant, zone: ZoneId): String = format(instant, zone, DATE)

    fun formatTime(instant: Instant, zone: ZoneId): String = format(instant, zone, TIME)

    fun formatDateTime(instant: Instant, zone: ZoneId): String = format(instant, zone, DATE_TIME)

    /* "Hôm nay, 14:30", "Hôm qua, ...", "Ngày mai, ..." hoặc "dd/MM/yyyy HH:mm". */
    fun formatRelative(instant: Instant, clock: Clock = Clock.systemDefaultZone()): String {
        val zone = clock.zone
        val label = when (daysBetween(clock.instant(), instant, zone)) {
            0L -> "Hôm nay"
            -1L -> "Hôm qua"
            1L -> "Ngày mai"
            else -> return formatDateTime(instant, zone)
        }
        return "$label, ${formatTime(instant, zone)}"
    }

    /* Đọc chuỗi "dd/MM/yyyy", trả về null nếu không hợp lệ. */
    fun parseDate(text: String): LocalDate? =
        try {
            LocalDate.parse(text.trim(), dateParser)
        } catch (e: DateTimeParseException) {
            null
        }
}
