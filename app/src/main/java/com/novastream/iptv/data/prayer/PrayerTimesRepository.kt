package com.novastream.iptv.data.prayer

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.Calendar
import java.util.concurrent.TimeUnit

enum class PrayerName(val key: String, val arName: String, val enName: String) {
    FAJR("Fajr", "الفجر", "Fajr"),
    DHUHR("Dhuhr", "الظهر", "Dhuhr"),
    ASR("Asr", "العصر", "Asr"),
    MAGHRIB("Maghrib", "المغرب", "Maghrib"),
    ISHA("Isha", "العشاء", "Isha")
}

data class PrayerSchedule(
    val city: String,
    val country: String,
    val dateLabel: String,
    val times: Map<PrayerName, String> // "HH:mm" 24-hour format
) {
    /**
     * Returns the next upcoming prayer and remaining minutes until it arrives.
     */
    fun nextPrayer(now: Calendar = Calendar.getInstance()): Pair<PrayerName, Int>? {
        val nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        for (prayer in PrayerName.entries) {
            val mins = parseMinutes(times[prayer]) ?: continue
            if (mins > nowMinutes) {
                return prayer to (mins - nowMinutes)
            }
        }
        // Wrap around to tomorrow's Fajr
        val fajrMins = parseMinutes(times[PrayerName.FAJR]) ?: return null
        return PrayerName.FAJR to ((24 * 60 - nowMinutes) + fajrMins)
    }

    /**
     * Returns the PrayerName if the current clock minute matches one of the 5 prayers.
     */
    fun matchingPrayerNow(now: Calendar = Calendar.getInstance()): PrayerName? {
        val nowH = now.get(Calendar.HOUR_OF_DAY)
        val nowM = now.get(Calendar.MINUTE)
        for (prayer in PrayerName.entries) {
            val raw = times[prayer] ?: continue
            val parts = raw.split(":")
            if (parts.size >= 2) {
                val h = parts[0].trim().toIntOrNull()
                val m = parts[1].trim().take(2).toIntOrNull()
                if (h == nowH && m == nowM) {
                    return prayer
                }
            }
        }
        return null
    }

    companion object {
        fun parseMinutes(hhmm: String?): Int? {
            if (hhmm.isNullOrBlank()) return null
            val parts = hhmm.split(":")
            if (parts.size < 2) return null
            val h = parts[0].trim().toIntOrNull() ?: return null
            val m = parts[1].trim().take(2).toIntOrNull() ?: return null
            return h * 60 + m
        }

        fun formatCountdown(totalMinutes: Int, isArabic: Boolean): String {
            val h = totalMinutes / 60
            val m = totalMinutes % 60
            return if (isArabic) {
                if (h > 0) "${h} س ${m} د" else "${m} دقيقة"
            } else {
                if (h > 0) "${h}h ${m}m" else "${m}m"
            }
        }
    }
}

private data class AladhanResponse(
    val code: Int? = null,
    val data: AladhanData? = null
)

private data class AladhanData(
    val timings: Map<String, String>? = null,
    val date: AladhanDate? = null
)

private data class AladhanDate(
    val readable: String? = null,
    val hijri: AladhanHijri? = null
)

private data class AladhanHijri(
    val day: String? = null,
    val month: AladhanHijriMonth? = null,
    val year: String? = null
)

private data class AladhanHijriMonth(
    val en: String? = null,
    val ar: String? = null
)

object PrayerTimesRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()

    // Public Makkah Adhan MP3 stream (reliable, HTTPS)
    const val ADHAN_AUDIO_URL = "https://www.islamcan.com/audio/adhan/azan2.mp3"

    suspend fun fetchTodaySchedule(
        city: String,
        country: String,
        method: Int = 5
    ): Result<PrayerSchedule> = withContext(Dispatchers.IO) {
        runCatching {
            val encCity = URLEncoder.encode(city.trim().ifBlank { "Cairo" }, "UTF-8")
            val encCountry = URLEncoder.encode(country.trim().ifBlank { "Egypt" }, "UTF-8")
            val url = "https://api.aladhan.com/v1/timingsByCity?city=$encCity&country=$encCountry&method=$method"
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Aladhan HTTP ${resp.code}")
                }
                val body = resp.body?.string().orEmpty()
                val parsed = gson.fromJson(body, AladhanResponse::class.java)
                val timings = parsed.data?.timings
                    ?: throw IllegalStateException("Empty prayer timings")

                val cleaned = linkedMapOf<PrayerName, String>()
                for (p in PrayerName.entries) {
                    val rawVal = timings[p.key] ?: continue
                    cleaned[p] = rawVal.substringBefore(" ").trim()
                }
                val hijri = parsed.data.date?.hijri
                val hijriLabel = if (hijri != null) {
                    "${hijri.day.orEmpty()} ${hijri.month?.ar ?: hijri.month?.en.orEmpty()} ${hijri.year.orEmpty()}"
                } else {
                    parsed.data.date?.readable.orEmpty()
                }
                PrayerSchedule(
                    city = city,
                    country = country,
                    dateLabel = hijriLabel.trim(),
                    times = cleaned
                )
            }
        }
    }
}
