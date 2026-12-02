package com.example.data.remote

import com.example.data.domain.WibTimeUtils
import com.example.data.model.BmkgRegion
import com.example.data.model.WeatherForecastInfo
import com.example.data.model.WeatherMoodBucket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private data class CachedBmkgForecast(
    val info: WeatherForecastInfo,
    val expiresAtMs: Long
)

/**
 * Official BMKG Public Weather API client:
 * https://api.bmkg.go.id/publik/prakiraan-cuaca?adm4={kode_wilayah_adm4}
 * Rate limit: 60 requests / minute / IP — mitigated with 30-minute per-region cache.
 * Mandatory attribution: "Sumber: BMKG".
 */
class BmkgWeatherService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private val cache = ConcurrentHashMap<String, CachedBmkgForecast>()

    suspend fun fetchForecast(
        region: BmkgRegion,
        usedDeviceLocation: Boolean,
        forceRefresh: Boolean = false
    ): Result<WeatherForecastInfo> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            cache[region.adm4]?.takeIf { it.expiresAtMs > now }?.let { cached ->
                return@withContext Result.success(
                    cached.info.copy(usedDeviceLocation = usedDeviceLocation)
                )
            }
        }

        val url = "https://api.bmkg.go.id/publik/prakiraan-cuaca?adm4=${region.adm4}"
        val result = runCatching {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "SOREVIA-Android/1.0")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("BMKG mengembalikan HTTP ${response.code}")
                }
                if (raw.isBlank()) {
                    throw IOException("Respons BMKG kosong")
                }
                parseBmkgWeatherJson(
                    rawJson = raw,
                    fallbackRegion = region,
                    usedDeviceLocation = usedDeviceLocation
                )
            }
        }

        result.onSuccess { forecast ->
            cache[region.adm4] = CachedBmkgForecast(
                info = forecast,
                expiresAtMs = System.currentTimeMillis() + BMKG_CACHE_TTL_MS
            )
        }
        result
    }

    companion object {
        private const val BMKG_CACHE_TTL_MS = 15 * 60 * 1000L

        /**
         * Verified Kemendagri adm4 codes accepted by https://api.bmkg.go.id/publik/prakiraan-cuaca?adm4=...
         */
        val VERIFIED_REGIONS: List<BmkgRegion> = listOf(
            BmkgRegion("31.71.03.1001", "Jakarta Pusat", "Kemayoran", "DKI Jakarta", -6.1667, 106.8500),
            BmkgRegion("32.73.03.1004", "Bandung", "Braga, Sumur Bandung", "Jawa Barat", -6.9175, 107.6191),
            BmkgRegion("35.78.04.1001", "Surabaya", "Genteng", "Jawa Timur", -7.2575, 112.7521),
            BmkgRegion("34.71.01.1001", "Yogyakarta", "Tegalrejo", "DI Yogyakarta", -7.7956, 110.3695),
            BmkgRegion("33.74.01.1001", "Semarang", "Semarang Tengah", "Jawa Tengah", -6.9932, 110.4203),
            BmkgRegion("35.73.01.1004", "Malang", "Kidul Dalem, Klojen", "Jawa Timur", -7.9666, 112.6326),
            BmkgRegion("32.71.01.1001", "Bogor", "Pabaton, Bogor Tengah", "Jawa Barat", -6.5971, 106.8060),
            BmkgRegion("12.71.07.1001", "Medan", "Medan Baru", "Sumatera Utara", 3.5952, 98.6722),
            BmkgRegion("16.71.04.1001", "Palembang", "19 Ilir, Bukit Kecil", "Sumatera Selatan", -2.9761, 104.7754),
            BmkgRegion("13.71.01.1001", "Padang", "Belakang Pondok", "Sumatera Barat", -0.9471, 100.4172),
            BmkgRegion("51.71.01.1001", "Denpasar", "Denpasar Selatan", "Bali", -8.6705, 115.2126),
            BmkgRegion("64.71.01.1001", "Balikpapan", "Klandasan Ulu", "Kalimantan Timur", -1.2379, 116.8529),
            BmkgRegion("73.71.03.1001", "Makassar", "Mariso", "Sulawesi Selatan", -5.1477, 119.4327),
            BmkgRegion("71.71.04.1003", "Manado", "Tikala Ares", "Sulawesi Utara", 1.4748, 124.8421)
        )

        val DEFAULT_REGION: BmkgRegion = VERIFIED_REGIONS.first()

        fun findByAdm4(adm4: String?): BmkgRegion {
            if (adm4.isNullOrBlank()) return DEFAULT_REGION
            val normalized = adm4.trim()
            return VERIFIED_REGIONS.firstOrNull { it.adm4 == normalized } ?: DEFAULT_REGION
        }

        fun findNearestRegion(
            lat: Double,
            lon: Double,
            cityHint: String? = null
        ): BmkgRegion {
            if (!cityHint.isNullOrBlank()) {
                val hintLower = cityHint.lowercase(Locale.ROOT)
                VERIFIED_REGIONS.firstOrNull { region ->
                    hintLower.contains(region.cityName.lowercase(Locale.ROOT)) ||
                        region.cityName.lowercase(Locale.ROOT).contains(hintLower)
                }?.let { return it }
            }
            return VERIFIED_REGIONS.minByOrNull { region ->
                haversineKm(lat, lon, region.lat, region.lon)
            } ?: DEFAULT_REGION
        }

        private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return r * c
        }

        fun parseBmkgWeatherJson(
            rawJson: String,
            fallbackRegion: BmkgRegion,
            usedDeviceLocation: Boolean,
            nowMs: Long = System.currentTimeMillis()
        ): WeatherForecastInfo {
            val root = JSONObject(rawJson)
            val lokasiTop = root.optJSONObject("lokasi")
            val dataArr = root.optJSONArray("data")
                ?: throw IOException("Data prakiraan cuaca BMKG tidak tersedia")
            if (dataArr.length() == 0) {
                throw IOException("Daftar prakiraan cuaca BMKG kosong")
            }

            val data0 = dataArr.getJSONObject(0)
            val lokasiObj = data0.optJSONObject("lokasi") ?: lokasiTop

            val kotkab = cleanRegionName(lokasiObj?.optString("kotkab"))
            val kecamatan = cleanRegionName(lokasiObj?.optString("kecamatan"))
            val provinsi = cleanRegionName(lokasiObj?.optString("provinsi"))

            val resolvedRegion = fallbackRegion.copy(
                cityName = kotkab.ifBlank { fallbackRegion.cityName },
                districtLabel = kecamatan.ifBlank { fallbackRegion.districtLabel },
                province = provinsi.ifBlank { fallbackRegion.province }
            )

            val cuacaOuter = data0.optJSONArray("cuaca")
                ?: throw IOException("Slot cuaca BMKG tidak ditemukan")

            val slots = mutableListOf<JSONObject>()
            for (i in 0 until cuacaOuter.length()) {
                when (val entry = cuacaOuter.opt(i)) {
                    is JSONArray -> {
                        for (j in 0 until entry.length()) {
                            entry.optJSONObject(j)?.let { slots.add(it) }
                        }
                    }
                    is JSONObject -> slots.add(entry)
                }
            }

            if (slots.isEmpty()) {
                throw IOException("Tidak ada slot cuaca BMKG untuk wilayah ini")
            }

            val chosenSlot = pickNearestSlot(slots, nowMs)
            val conditionDesc = chosenSlot.optString("weather_desc")
                .ifBlank { chosenSlot.optString("weather_desc_en") }
                .trim()
                .ifBlank { "Cerah Berawan" }
            val temp = chosenSlot.optInt("t", chosenSlot.optDouble("t", 28.0).toInt())
            val humidity = if (chosenSlot.has("hu")) chosenSlot.optInt("hu", 0).takeIf { it > 0 } else null
            val localDateTime = chosenSlot.optString("local_datetime")
                .ifBlank { chosenSlot.optString("datetime") }
                .trim()
            val iconUrl = chosenSlot.optString("image").trim().takeIf {
                it.startsWith("http://") || it.startsWith("https://")
            }

            val moodBucket = mapWeatherToMoodBucket(
                conditionDesc = conditionDesc,
                tempCelsius = temp,
                nowMs = nowMs
            )

            val prompt = buildAtmosphericPrompt(
                cityName = resolvedRegion.cityName,
                conditionDesc = conditionDesc,
                moodBucket = moodBucket
            )

            return WeatherForecastInfo(
                region = resolvedRegion,
                conditionDesc = conditionDesc,
                temperatureCelsius = temp,
                humidityPercent = humidity,
                updatedAtLabel = formatBmkgTimeLabel(localDateTime),
                atmosphericPrompt = prompt,
                moodBucket = moodBucket,
                iconCode = iconUrl,
                usedDeviceLocation = usedDeviceLocation,
                fetchedAtWibLabel = WibTimeUtils.formatWibClockLabel(nowMs),
                fetchedAtMs = nowMs
            )
        }

        fun mapWeatherToMoodBucket(
            conditionDesc: String,
            tempCelsius: Int,
            nowMs: Long = System.currentTimeMillis(),
            timeZone: TimeZone = WibTimeUtils.ZONE_WIB
        ): WeatherMoodBucket {
            val lower = conditionDesc.lowercase(Locale.ROOT)
            val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMs }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            val isNight = hour >= 19 || hour <= 4

            return when {
                lower.contains("hujan") ||
                    lower.contains("rain") ||
                    lower.contains("petir") ||
                    lower.contains("badai") ||
                    lower.contains("gerimis") -> WeatherMoodBucket.RAINY

                isNight || tempCelsius <= 22 || lower.contains("kabut") -> WeatherMoodBucket.NIGHT_CHILL

                lower.contains("cerah berawan") ||
                    lower.contains("berawan") ||
                    lower.contains("mendung") ||
                    lower.contains("cloud") -> WeatherMoodBucket.CLOUDY_COOL

                lower.contains("cerah") || lower.contains("clear") || lower.contains("sunny") ->
                    WeatherMoodBucket.CLEAR_BRIGHT

                else -> WeatherMoodBucket.CLOUDY_COOL
            }
        }

        private fun buildAtmosphericPrompt(
            cityName: String,
            conditionDesc: String,
            moodBucket: WeatherMoodBucket
        ): String {
            return when (moodBucket) {
                WeatherMoodBucket.RAINY ->
                    "$cityName sedang ${conditionDesc.lowercase(Locale.ROOT)}. Temani suasananya dengan musik akustik pilihan."
                WeatherMoodBucket.CLEAR_BRIGHT ->
                    "$cityName sedang ${conditionDesc.lowercase(Locale.ROOT)}. Tambah semangat dengan lagu ceria pilihan."
                WeatherMoodBucket.NIGHT_CHILL ->
                    "$cityName bernuansa ${conditionDesc.lowercase(Locale.ROOT)}. Dengarkan musik tenang untuk menemani istirahat."
                WeatherMoodBucket.CLOUDY_COOL ->
                    "$cityName sedang ${conditionDesc.lowercase(Locale.ROOT)}. Nikmati alunan santai pilihan untuk harimu."
            }
        }

        private fun cleanRegionName(raw: String?): String {
            if (raw.isNullOrBlank() || raw.equals("null", ignoreCase = true)) return ""
            return raw
                .replace(Regex("^Kota\\s+Adm\\.?\\s*", RegexOption.IGNORE_CASE), "Jakarta ")
                .replace("Jakarta  ", "Jakarta ")
                .trim()
        }

        private fun pickNearestSlot(slots: List<JSONObject>, nowMs: Long): JSONObject {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val localFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

            return slots.minByOrNull { slot ->
                val utcRaw = slot.optString("utc_datetime").trim()
                val localRaw = slot.optString("local_datetime").trim()
                val slotMs = runCatching {
                    when {
                        utcRaw.isNotBlank() -> localFmt.apply {
                            timeZone = TimeZone.getTimeZone("UTC")
                        }.parse(utcRaw)?.time
                        localRaw.isNotBlank() -> localFmt.apply {
                            timeZone = WibTimeUtils.ZONE_WIB
                        }.parse(localRaw)?.time
                        slot.optString("datetime").isNotBlank() ->
                            fmt.parse(slot.optString("datetime"))?.time
                        else -> null
                    }
                }.getOrNull()
                if (slotMs != null) abs(slotMs - nowMs) else Long.MAX_VALUE
            } ?: slots.first()
        }

        private fun formatBmkgTimeLabel(raw: String): String {
            if (raw.isBlank()) return "Prakiraan terkini"
            val match = Regex("(\\d{2}:\\d{2})").find(raw)
            return if (match != null) "Prakiraan ${match.groupValues[1]} WIB" else raw.take(16)
        }
    }
}
