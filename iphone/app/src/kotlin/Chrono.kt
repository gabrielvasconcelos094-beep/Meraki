package java.time.temporal
import java.time.LocalDate
enum class ChronoUnit(private val d: Long) { DAYS(1), WEEKS(7); fun between(a: LocalDate, b: LocalDate): Long = (b.toEpochDay() - a.toEpochDay()) / d }
