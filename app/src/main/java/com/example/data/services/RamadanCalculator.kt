package com.example.data.services

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.icu.util.IslamicCalendar
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

data class RamadanCity(
    val id: String,
    val name: String,
    val countryFlag: String,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String,
    val fajrAngle: Double = 18.0,
    val ishaAngle: Double = 17.0
)

data class RamadanDaySchedule(
    val ramadanDay: Int,
    val gregorianLabel: String,
    val hijriLabel: String,
    val imsak: String,
    val fajr: String,
    val sunrise: String,
    val dhuhr: String,
    val asr: String,
    val maghribIftar: String,
    val isha: String,
    val imsakMinutes: Int,
    val iftarMinutes: Int
)

object RamadanCityCatalog {
    val cities: List<RamadanCity> = listOf(
        RamadanCity("paris", "Paris", "\uD83C\uDDEB\uD83C\uDDF7", 48.8566, 2.3522, "Europe/Paris", fajrAngle = 12.0, ishaAngle = 12.0),
        RamadanCity("casablanca", "Casablanca", "\uD83C\uDDF2\uD83C\uDDE6", 33.5731, -7.5898, "Africa/Casablanca", fajrAngle = 19.0, ishaAngle = 17.0),
        RamadanCity("rabat", "Rabat", "\uD83C\uDDF2\uD83C\uDDE6", 34.0209, -6.8416, "Africa/Casablanca", fajrAngle = 19.0, ishaAngle = 17.0),
        RamadanCity("algiers", "Alger", "\uD83C\uDDE9\uD83C\uDDFF", 36.7538, 3.0588, "Africa/Algiers", fajrAngle = 18.0, ishaAngle = 17.0),
        RamadanCity("tunis", "Tunis", "\uD83C\uDDF9\uD83C\uDDF3", 36.8065, 10.1815, "Africa/Tunis", fajrAngle = 18.0, ishaAngle = 18.0),
        RamadanCity("mecca", "La Mecque", "\uD83C\uDDF8\uD83C\uDDE6", 21.3891, 39.8579, "Asia/Riyadh", fajrAngle = 18.5, ishaAngle = 18.5),
        RamadanCity("cairo", "Le Caire", "\uD83C\uDDEA\uD83C\uDDEC", 30.0444, 31.2357, "Africa/Cairo", fajrAngle = 19.5, ishaAngle = 17.5),
        RamadanCity("brussels", "Bruxelles", "\uD83C\uDDE7\uD83C\uDDEA", 50.8503, 4.3517, "Europe/Brussels", fajrAngle = 15.0, ishaAngle = 15.0),
        RamadanCity("london", "Londres", "\uD83C\uDDEC\uD83C\uDDE7", 51.5072, -0.1276, "Europe/London", fajrAngle = 15.0, ishaAngle = 15.0),
        RamadanCity("montreal", "Montréal", "\uD83C\uDDE8\uD83C\uDDE6", 45.5017, -73.5673, "America/Toronto", fajrAngle = 15.0, ishaAngle = 15.0)
    )

    fun findById(id: String): RamadanCity = cities.firstOrNull { it.id == id } ?: cities.first()
}

/**
 * Pure astronomical offline calculation for Prayer, Imsak, Iftar & 30-day Hijri Ramadan schedule.
 */
object RamadanAstronomicalCalculator {

    private val hijriMonths = listOf(
        "Mouharram", "Safar", "Rabi' al-Awwal", "Rabi' ath-Thani",
        "Joumada al-Oula", "Joumada ath-Thania", "Rajab", "Cha'ban",
        "Ramadan", "Chawwal", "Dhou al-Qi'da", "Dhou al-Hijja"
    )

    fun currentHijriDateLabel(nowMs: Long = System.currentTimeMillis()): String {
        val ic = IslamicCalendar()
        ic.timeInMillis = nowMs
        val day = ic.get(IslamicCalendar.DAY_OF_MONTH)
        val monthIdx = ic.get(IslamicCalendar.MONTH).coerceIn(0, 11)
        val year = ic.get(IslamicCalendar.YEAR)
        return "$day ${hijriMonths[monthIdx]} $year H"
    }

    fun calculateDaySchedule(
        city: RamadanCity,
        year: Int,
        month1Based: Int,
        dayOfMonth: Int,
        ramadanDayNumber: Int = 1
    ): RamadanDaySchedule {
        val tz = TimeZone.getTimeZone(city.timeZoneId)
        val cal = Calendar.getInstance(tz).apply {
            set(year, month1Based - 1, dayOfMonth, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val tzOffsetHours = tz.getOffset(cal.timeInMillis) / 3_600_000.0
        val jd = julianDate(year, month1Based, dayOfMonth) - city.longitude / 360.0

        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sinDeg(g) + 0.020 * sinDeg(2 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = radToDeg(atan2(cosDeg(e) * sinDeg(l), cosDeg(l))) / 15.0
        val eqTime = (q / 15.0) - fixHour(ra)
        val decl = radToDeg(asin(sinDeg(e) * sinDeg(l)))

        val dhuhrHour = fixHour(12.0 + tzOffsetHours - city.longitude / 15.0 - eqTime)
        val sunriseHour = dhuhrHour - sunAngleTimeOffset(0.833, city.latitude, decl)
        val sunsetHour = dhuhrHour + sunAngleTimeOffset(0.833, city.latitude, decl)
        val fajrHour = dhuhrHour - sunAngleTimeOffset(city.fajrAngle, city.latitude, decl)
        val imsakHour = fajrHour - (10.0 / 60.0)
        val asrHour = dhuhrHour + asrTimeOffset(1.0, city.latitude, decl)
        val ishaHour = dhuhrHour + sunAngleTimeOffset(city.ishaAngle, city.latitude, decl)

        val ic = IslamicCalendar()
        ic.timeInMillis = cal.timeInMillis
        val hDay = ic.get(IslamicCalendar.DAY_OF_MONTH)
        val hMonth = hijriMonths[ic.get(IslamicCalendar.MONTH).coerceIn(0, 11)]
        val hYear = ic.get(IslamicCalendar.YEAR)

        val gregLabel = String.format(Locale.getDefault(), "%02d/%02d/%04d", dayOfMonth, month1Based, year)
        val hijriLabel = "$hDay $hMonth $hYear"

        val imsakMin = toMinutes(imsakHour)
        val iftarMin = toMinutes(sunsetHour)

        return RamadanDaySchedule(
            ramadanDay = ramadanDayNumber,
            gregorianLabel = gregLabel,
            hijriLabel = hijriLabel,
            imsak = formatHour(imsakHour),
            fajr = formatHour(fajrHour),
            sunrise = formatHour(sunriseHour),
            dhuhr = formatHour(dhuhrHour),
            asr = formatHour(asrHour),
            maghribIftar = formatHour(sunsetHour),
            isha = formatHour(ishaHour),
            imsakMinutes = imsakMin,
            iftarMinutes = iftarMin
        )
    }

    /**
     * Generates the 30-day calendar for the upcoming/current Hijri Ramadan month.
     */
    fun generateRamadanMonthCalendar(city: RamadanCity, nowMs: Long = System.currentTimeMillis()): List<RamadanDaySchedule> {
        val tz = TimeZone.getTimeZone(city.timeZoneId)
        val icuTz = android.icu.util.TimeZone.getTimeZone(city.timeZoneId)
        val ic = IslamicCalendar(icuTz).apply {
            timeInMillis = nowMs
        }
        val currentHijriMonth = ic.get(IslamicCalendar.MONTH)
        val currentHijriYear = ic.get(IslamicCalendar.YEAR)
        val targetHijriYear = if (currentHijriMonth > IslamicCalendar.RAMADAN) currentHijriYear + 1 else currentHijriYear

        val ramadanStart = IslamicCalendar(icuTz).apply {
            set(IslamicCalendar.YEAR, targetHijriYear)
            set(IslamicCalendar.MONTH, IslamicCalendar.RAMADAN)
            set(IslamicCalendar.DAY_OF_MONTH, 1)
        }
        val gregCal = Calendar.getInstance(tz).apply {
            timeInMillis = ramadanStart.timeInMillis
        }

        return (1..30).map { rDay ->
            val sched = calculateDaySchedule(
                city = city,
                year = gregCal.get(Calendar.YEAR),
                month1Based = gregCal.get(Calendar.MONTH) + 1,
                dayOfMonth = gregCal.get(Calendar.DAY_OF_MONTH),
                ramadanDayNumber = rDay
            )
            gregCal.add(Calendar.DAY_OF_MONTH, 1)
            sched
        }
    }

    fun todaySchedule(city: RamadanCity, nowMs: Long = System.currentTimeMillis()): RamadanDaySchedule {
        val tz = TimeZone.getTimeZone(city.timeZoneId)
        val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMs }
        return calculateDaySchedule(
            city = city,
            year = cal.get(Calendar.YEAR),
            month1Based = cal.get(Calendar.MONTH) + 1,
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
            ramadanDayNumber = 0
        )
    }

    private fun sunAngleTimeOffset(angle: Double, lat: Double, decl: Double): Double {
        val top = -sinDeg(angle) - sinDeg(lat) * sinDeg(decl)
        val bottom = cosDeg(lat) * cosDeg(decl)
        val ratio = (top / bottom).coerceIn(-1.0, 1.0)
        return radToDeg(acos(ratio)) / 15.0
    }

    private fun asrTimeOffset(factor: Double, lat: Double, decl: Double): Double {
        val targetAngle = -radToDeg(atan2(1.0, factor + tan(degToRad(kotlin.math.abs(lat - decl)))))
        return sunAngleTimeOffset(targetAngle, lat, decl)
    }

    private fun julianDate(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun toMinutes(hours: Double): Int {
        val total = Math.round(fixHour(hours) * 60.0).toInt()
        return total.coerceIn(0, 23 * 60 + 59)
    }

    private fun formatHour(hours: Double): String {
        val totalMin = toMinutes(hours)
        val h = totalMin / 60
        val m = totalMin % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    private fun fixAngle(a: Double): Double = a - 360.0 * floor(a / 360.0)
    private fun fixHour(h: Double): Double = h - 24.0 * floor(h / 24.0)
    private fun degToRad(d: Double): Double = d * Math.PI / 180.0
    private fun radToDeg(r: Double): Double = r * 180.0 / Math.PI
    private fun sinDeg(d: Double): Double = sin(degToRad(d))
    private fun cosDeg(d: Double): Double = cos(degToRad(d))
}

object RamadanNotificationHelper {
    const val CHANNEL_ID = "rokhou_ramadan_alerts"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Alertes Ramadan (Imsak & Iftar)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Rappels quotidiens d'Imsak et d'Iftar pour ROKHOU WORLD LAUNCHER"
            }
            nm.createNotificationChannel(ch)
        }
    }

    fun postAlert(context: Context, title: String, message: String): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(3019, notification)
        return true
    }
}
