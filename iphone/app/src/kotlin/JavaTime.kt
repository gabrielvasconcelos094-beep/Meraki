@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
package java.time

import java.time.format.DateTimeFormatter
import java.time.format.Nomes
import java.time.format.TextStyle
import java.util.Locale
import kotlin.js.js

// O pedaço de java.time que o Meraki usa, com o mesmo comportamento, para o código do Android compilar sem mudar.

enum class DayOfWeek { MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY, SUNDAY;
    val value get() = ordinal + 1
    fun plus(n: Long) = entries[(ordinal + n).mod(7L).toInt()]
    fun getDisplayName(s: TextStyle, l: Locale) = if (s.curto) Nomes.dias[ordinal].take(3) + "." else Nomes.dias[ordinal]
    companion object { fun of(v: Int) = entries[v - 1] } }
enum class Month { JANUARY, FEBRUARY, MARCH, APRIL, MAY, JUNE, JULY, AUGUST, SEPTEMBER, OCTOBER, NOVEMBER, DECEMBER;
    val value get() = ordinal + 1
    fun getDisplayName(s: TextStyle, l: Locale) = if (s.curto) Nomes.meses[ordinal].take(3) + "." else Nomes.meses[ordinal] }

private fun p2(n: Int) = n.toString().padStart(2, '0')

class LocalDate private constructor(val year: Int, val monthValue: Int, val dayOfMonth: Int) : Comparable<LocalDate> {
    fun toEpochDay(): Long { // days_from_civil
        val y = year.toLong() - (if (monthValue <= 2) 1 else 0); val era = y.floorDiv(400L); val yoe = y - era * 400
        val doy = (153 * (monthValue + (if (monthValue > 2) -3 else 9)) + 2) / 5 + dayOfMonth - 1
        return era * 146097 + yoe * 365 + yoe / 4 - yoe / 100 + doy - 719468
    }
    val dayOfWeek: DayOfWeek get() = DayOfWeek.entries[(toEpochDay() + 3).mod(7L).toInt()]
    val month: Month get() = Month.entries[monthValue - 1]
    fun format(f: DateTimeFormatter) = f.format(this)
    val dayOfYear: Int get() = (toEpochDay() - of(year, 1, 1).toEpochDay()).toInt() + 1
    fun lengthOfMonth() = when (monthValue) { 2 -> if (year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) 29 else 28; 4, 6, 9, 11 -> 30; else -> 31 }
    fun plusDays(n: Long) = if (n == 0L) this else ofEpochDay(toEpochDay() + n)
    fun minusDays(n: Long) = plusDays(-n)
    fun plusWeeks(n: Long) = plusDays(n * 7)
    fun minusWeeks(n: Long) = plusDays(-n * 7)
    fun plusMonths(n: Long): LocalDate { val t = year * 12L + monthValue - 1 + n; val y = t.floorDiv(12L).toInt(); val m = t.mod(12L).toInt() + 1
        return LocalDate(y, m, minOf(dayOfMonth, LocalDate(y, m, 1).lengthOfMonth())) }
    fun minusMonths(n: Long) = plusMonths(-n)
    fun plusYears(n: Long) = plusMonths(n * 12)
    fun minusYears(n: Long) = plusMonths(-n * 12)
    fun withDayOfMonth(d: Int) = of(year, monthValue, d)
    fun with(d: DayOfWeek) = plusDays((d.ordinal - dayOfWeek.ordinal).toLong())
    fun atTime(h: Int, m: Int) = LocalDateTime(this, LocalTime.of(h, m))
    fun atTime(t: LocalTime) = LocalDateTime(this, t)
    fun atStartOfDay() = LocalDateTime(this, LocalTime.MIDNIGHT)
    fun atStartOfDay(z: ZoneId) = noFuso(LocalDateTime(this, LocalTime.MIDNIGHT), z)
    fun isBefore(o: LocalDate) = compareTo(o) < 0
    fun isAfter(o: LocalDate) = compareTo(o) > 0
    override fun compareTo(other: LocalDate) = if (year != other.year) year.compareTo(other.year) else if (monthValue != other.monthValue) monthValue - other.monthValue else dayOfMonth - other.dayOfMonth
    override fun equals(other: Any?) = other is LocalDate && compareTo(other) == 0
    override fun hashCode() = (year shl 11) + (monthValue shl 6) + dayOfMonth
    override fun toString() = (if (year < 0) "-" else if (year > 9999) "+" else "") + kotlin.math.abs(year).toString().padStart(4, '0') + "-" + p2(monthValue) + "-" + p2(dayOfMonth)
    companion object {
        val MIN = LocalDate(-999999999, 1, 1); val MAX = LocalDate(999999999, 12, 31)
        fun of(y: Int, m: Int, d: Int): LocalDate { require(m in 1..12 && d in 1..LocalDate(y, m, 1).lengthOfMonth()) { "data invalida" }; return LocalDate(y, m, d) }
        fun ofEpochDay(e: Long): LocalDate { val z = e + 719468; val era = z.floorDiv(146097L); val doe = z - era * 146097
            val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365; val doy = doe - (365 * yoe + yoe / 4 - yoe / 100); val mp = (5 * doy + 2) / 153
            val m = (if (mp < 10) mp + 3 else mp - 9).toInt(); return LocalDate((yoe + era * 400 + (if (m <= 2) 1 else 0)).toInt(), m, (doy - (153 * mp + 2) / 5 + 1).toInt()) }
        fun parse(s: String): LocalDate { val r = Regex("([+-]?\\d{4,9})-(\\d\\d)-(\\d\\d)").matchEntire(s) ?: throw IllegalArgumentException(s); val (y, m, d) = r.destructured; return of(y.toInt(), m.toInt(), d.toInt()) }
        fun now(): LocalDate = Instant.now().atZone(ZoneId.systemDefault()).toLocalDate()
    }
}
class LocalTime private constructor(val hour: Int, val minute: Int, val second: Int, val nano: Int) : Comparable<LocalTime> {
    fun toSecondOfDay() = hour * 3600 + minute * 60 + second
    override fun compareTo(other: LocalTime) = compareValuesBy(this, other, { it.toSecondOfDay() }, { it.nano })
    override fun equals(other: Any?) = other is LocalTime && compareTo(other) == 0
    override fun hashCode() = toSecondOfDay()
    override fun toString() = p2(hour) + ":" + p2(minute)
    companion object { val MIDNIGHT = LocalTime(0, 0, 0, 0); val NOON = LocalTime(12, 0, 0, 0); fun now(): LocalTime = Instant.now().atZone(ZoneId.systemDefault()).toLocalTime(); fun of(h: Int, m: Int) = LocalTime(h, m, 0, 0); fun ofSecond(s: Int, n: Int) = LocalTime(s / 3600, s / 60 % 60, s % 60, n) }
}
data class LocalDateTime(private val d: LocalDate, private val t: LocalTime) : Comparable<LocalDateTime> {
    fun toLocalDate() = d; fun toLocalTime() = t
    fun atZone(z: ZoneId) = noFuso(this, z)
    fun toInstant(z: ZoneOffset) = noFuso(this, z).toInstant()
    fun plusMinutes(n: Long): LocalDateTime { val s = d.toEpochDay() * 86400 + t.toSecondOfDay() + n * 60; return LocalDateTime(LocalDate.ofEpochDay(s.floorDiv(86400L)), LocalTime.ofSecond(s.mod(86400L).toInt(), t.nano)) }
    fun minusMinutes(n: Long) = plusMinutes(-n)
    fun plusHours(n: Long) = plusMinutes(n * 60)
    fun minusHours(n: Long) = plusMinutes(-n * 60)
    fun isBefore(o: LocalDateTime) = compareTo(o) < 0
    fun isAfter(o: LocalDateTime) = compareTo(o) > 0
    override fun compareTo(other: LocalDateTime) = d.compareTo(other.d).let { if (it != 0) it else t.compareTo(other.t) }
    override fun toString() = "${d}T$t"
    companion object { fun parse(s: String): LocalDateTime { val (a, b) = s.split('T'); val h = b.split(':'); return LocalDateTime(LocalDate.parse(a), LocalTime.of(h[0].toInt(), h[1].toInt())) } }
}
/** Hora local com fuso. No salto do horário de verão a hora anda para a frente; na repetida vale a primeira: como no Java. */
class ZonedDateTime internal constructor(private val l: LocalDateTime, private val z: ZoneId, private val desvio: Int) {
    val hour get() = l.toLocalTime().hour; val minute get() = l.toLocalTime().minute
    fun toLocalDate() = l.toLocalDate(); fun toLocalTime() = l.toLocalTime(); fun toLocalDateTime() = l
    fun toInstant() = Instant.ofEpochSecond(l.semFuso() - desvio, l.toLocalTime().nano)
    fun format(f: DateTimeFormatter) = f.format(this)
}
internal fun LocalDateTime.semFuso(): Long = toLocalDate().toEpochDay() * 86400 + toLocalTime().toSecondOfDay()
internal fun noFuso(l: LocalDateTime, z: ZoneId): ZonedDateTime {
    val s = l.semFuso()
    val antes = z.desvioEm(s - 86400); val depois = z.desvioEm(s + 86400)
    val a = z.desvioEm(s - antes) == antes; val b = z.desvioEm(s - depois) == depois
    val d = if (a) antes else if (b) depois else {
        val q = s + depois - antes // hora que não existe: anda o tamanho do salto
        return ZonedDateTime(LocalDateTime(LocalDate.ofEpochDay(q.floorDiv(86400L)), LocalTime.ofSecond(q.mod(86400L).toInt(), l.toLocalTime().nano)), z, depois)
    }
    return ZonedDateTime(l, z, d)
}

private fun fusoDoAparelho(): String = js("(Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC')")
/** Desvio em segundos no instante dado, perguntando ao navegador; -999999 se ele não conhece o fuso. */
private fun desvioDoNavegador(id: String, ms: Double): Int = js("""(function () {
    try {
        var c = globalThis.__merakiFusos || (globalThis.__merakiFusos = {});
        var f = c[id] || (c[id] = new Intl.DateTimeFormat('en-US', { timeZone: id, hourCycle: 'h23', year: 'numeric', month: 'numeric', day: 'numeric', hour: 'numeric', minute: 'numeric', second: 'numeric', era: 'short' }));
        var p = {}; f.formatToParts(new Date(ms)).forEach(function (x) { p[x.type] = x.value; });
        var y = +p.year; if (/B/.test(p.era)) y = 1 - y;
        var d = new Date(0); d.setUTCFullYear(y, +p.month - 1, +p.day); d.setUTCHours(+p.hour, +p.minute, +p.second, 0);
        return Math.round((d.getTime() - Math.floor(ms / 1000) * 1000) / 1000);
    } catch (e) { return -999999; }
})()""")

open class ZoneId internal constructor(val id: String, private val fixo: Int?) {
    private val horas = HashMap<Long, Int>() // os fusos mudam em horas cheias (ou quartos): perguntar uma vez por quarto de hora basta
    internal open fun desvioEm(s: Long): Int = fixo ?: horas.getOrPut(s.floorDiv(900L)) { desvioDoNavegador(id, s.floorDiv(900L) * 900_000.0) }
    override fun toString() = id
    override fun equals(other: Any?) = other is ZoneId && other.id == id
    override fun hashCode() = id.hashCode()
    companion object {
        private val feitos = HashMap<String, ZoneId>()
        fun of(s: String): ZoneId = feitos.getOrPut(s) {
            if (s == "Z" || s == "UTC") ZoneId(s, 0)
            else { require(desvioDoNavegador(s, 0.0) != -999999) { "fuso desconhecido: $s" }; ZoneId(s, null) }
        }
        fun systemDefault(): ZoneId = runCatching { of(fusoDoAparelho()) }.getOrElse { of("UTC") }
    }
}
class ZoneOffset private constructor(s: Int) : ZoneId(if (s == 0) "Z" else (if (s < 0) "-" else "+") + p2(kotlin.math.abs(s) / 3600) + ":" + p2(kotlin.math.abs(s) / 60 % 60), s) {
    companion object { val UTC = ZoneOffset(0); fun ofHours(h: Int) = if (h == 0) UTC else ZoneOffset(h * 3600) } }
class Duration private constructor(private val ms: Long) { fun toMillis() = ms; fun toMinutes() = ms / 60_000; fun toHours() = ms / 3_600_000
    companion object { fun between(a: Instant, b: Instant) = Duration(b.toEpochMilli() - a.toEpochMilli()); fun ofMinutes(m: Long) = Duration(m * 60_000); fun ofHours(h: Long) = Duration(h * 3_600_000); fun ofDays(d: Long) = Duration(d * 86_400_000) } }
class Instant private constructor(val epochSecond: Long, val nano: Int) : Comparable<Instant> {
    fun toEpochMilli() = epochSecond * 1000 + nano / 1_000_000
    fun atZone(z: ZoneId): ZonedDateTime { val o = z.desvioEm(epochSecond); val s = epochSecond + o; return ZonedDateTime(LocalDateTime(LocalDate.ofEpochDay(s.floorDiv(86400L)), LocalTime.ofSecond(s.mod(86400L).toInt(), nano)), z, o) }
    fun plusSeconds(n: Long) = ofEpochSecond(epochSecond + n, nano); fun minusSeconds(n: Long) = plusSeconds(-n); fun plusMillis(n: Long) = ofEpochMilli(toEpochMilli() + n); fun plus(d: Duration) = plusMillis(d.toMillis()); fun minus(d: Duration) = plusMillis(-d.toMillis())
    fun isBefore(o: Instant) = compareTo(o) < 0
    fun isAfter(o: Instant) = compareTo(o) > 0
    override fun compareTo(other: Instant) = compareValuesBy(this, other, { it.epochSecond }, { it.nano })
    override fun equals(other: Any?) = other is Instant && compareTo(other) == 0
    override fun hashCode() = epochSecond.hashCode() + 51 * nano
    override fun toString(): String { val l = atZone(ZoneOffset.UTC); val t = l.toLocalTime(); val f = if (nano == 0) "" else { val n = nano.toString().padStart(9, '0'); "." + if (n.endsWith("000000")) n.take(3) else if (n.endsWith("000")) n.take(6) else n }
        return "${l.toLocalDate()}T$t:${p2(t.second)}${f}Z" }
    companion object {
        val EPOCH = Instant(0, 0)
        fun ofEpochSecond(s: Long, n: Int = 0) = Instant(s, n)
        fun ofEpochMilli(m: Long) = Instant(m.floorDiv(1000L), m.mod(1000L).toInt() * 1_000_000)
        fun now(): Instant { val i = kotlin.time.Clock.System.now(); return Instant(i.epochSeconds, i.nanosecondsOfSecond) }
        fun parse(s: String): Instant { val i = kotlin.time.Instant.parse(s); return Instant(i.epochSeconds, i.nanosecondsOfSecond) }
    }
}
