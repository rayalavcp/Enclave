package io.github.rayalavcp.enclave.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import io.github.rayalavcp.enclave.data.Effect
import io.github.rayalavcp.enclave.data.LauncherPrefs
import io.github.rayalavcp.enclave.data.TempUnit
import io.github.rayalavcp.enclave.data.WeatherNow
import io.github.rayalavcp.enclave.data.WeatherPlace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.roundToInt

/** What a WMO weather code looks like, for the label and the line icon. */
enum class Sky { CLEAR, PARTLY, CLOUDY, FOG, DRIZZLE, RAIN, SNOW, STORM }

object WeatherCodes {
    /** WMO codes as used by Open-Meteo. */
    fun sky(code: Int): Sky = when (code) {
        0 -> Sky.CLEAR
        1, 2 -> Sky.PARTLY
        3 -> Sky.CLOUDY
        45, 48 -> Sky.FOG
        51, 53, 55, 56, 57 -> Sky.DRIZZLE
        61, 63, 65, 66, 67, 80, 81, 82 -> Sky.RAIN
        71, 73, 75, 77, 85, 86 -> Sky.SNOW
        95, 96, 99 -> Sky.STORM
        else -> Sky.CLOUDY
    }

    fun label(code: Int): String = when (code) {
        0 -> "Clear"
        1 -> "Mostly clear"
        2 -> "Partly cloudy"
        3 -> "Cloudy"
        45, 48 -> "Fog"
        51, 53, 55 -> "Drizzle"
        56, 57 -> "Freezing drizzle"
        61 -> "Light rain"
        63 -> "Rain"
        65 -> "Heavy rain"
        66, 67 -> "Freezing rain"
        71 -> "Light snow"
        73 -> "Snow"
        75 -> "Heavy snow"
        77 -> "Snow grains"
        80, 81, 82 -> "Showers"
        85, 86 -> "Snow showers"
        95 -> "Thunderstorm"
        96, 99 -> "Thunderstorm with hail"
        else -> "—"
    }

    /** The wallpaper effect that matches the weather. */
    fun effect(code: Int, isDay: Boolean): Effect = when (sky(code)) {
        Sky.RAIN, Sky.DRIZZLE, Sky.STORM -> Effect.RAIN
        Sky.SNOW -> Effect.SNOW
        Sky.FOG -> Effect.FOG
        Sky.CLEAR, Sky.PARTLY -> if (isDay) Effect.NONE else Effect.STARS
        Sky.CLOUDY -> Effect.NONE
    }
}

object Temps {
    /** Fahrenheit only for the few countries that use it; Celsius elsewhere. */
    fun usesFahrenheit(unit: TempUnit, locale: Locale = Locale.getDefault()) = when (unit) {
        TempUnit.CELSIUS -> false
        TempUnit.FAHRENHEIT -> true
        TempUnit.AUTO -> locale.country in setOf("US", "LR", "MM", "BS", "BZ", "KY", "PW", "FM", "MH")
    }

    fun format(celsius: Double, fahrenheit: Boolean): String {
        val v = if (fahrenheit) celsius * 9 / 5 + 32 else celsius
        return "${v.roundToInt()}°"
    }
}

/**
 * Weather from Open-Meteo (free, no account or key). Uses the city the user picked,
 * or the phone's last known approximate location if they allowed it.
 */
class WeatherRepository(private val context: Context, private val prefs: LauncherPrefs) {

    /** Fetches new weather if the saved one is older than [maxAgeMs]. Returns an error message, or null. */
    suspend fun refresh(maxAgeMs: Long = 30 * 60_000L): String? = withContext(Dispatchers.IO) {
        val s = prefs.settings.value
        val last = s.weather
        if (last != null && System.currentTimeMillis() - last.fetchedAt < maxAgeMs) return@withContext null
        val place = s.weatherPlace ?: approximateLocation()
            ?: return@withContext "Choose a city, or allow approximate location, for weather."
        runCatching { fetch(place) }
            .onSuccess { prefs.setWeather(it) }
            .exceptionOrNull()?.let { "Couldn't get the weather" }
    }

    /** City search for the settings screen. */
    suspend fun search(query: String): List<WeatherPlace> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val lang = Locale.getDefault().language.ifBlank { "en" }
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=${URLEncoder.encode(query.trim(), "UTF-8")}&count=8&language=$lang"
        val results = JSONObject(get(url)).optJSONArray("results") ?: return@withContext emptyList()
        (0 until results.length()).map { i ->
            val r = results.getJSONObject(i)
            val name = listOfNotNull(r.optString("name").takeIf { it.isNotBlank() },
                r.optString("admin1").takeIf { it.isNotBlank() },
                r.optString("country").takeIf { it.isNotBlank() }).distinct().joinToString(", ")
            WeatherPlace(name, r.getDouble("latitude"), r.getDouble("longitude"))
        }
    }

    private fun fetch(place: WeatherPlace): WeatherNow {
        // Rounded to 2 decimals (about 1 km): enough for weather, without sending an exact position.
        val lat = "%.2f".format(Locale.US, place.lat)
        val lon = "%.2f".format(Locale.US, place.lon)
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,weather_code,is_day&daily=temperature_2m_max,temperature_2m_min" +
            "&timezone=auto&forecast_days=1"
        return parse(get(url), place.name.substringBefore(","))
    }

    private fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.instanceFollowRedirects = false
        conn.readTimeout = 10_000
        try {
            check(conn.responseCode == 200) { "HTTP ${conn.responseCode}" }
            // Responses are a few KB; refuse anything huge.
            return conn.inputStream.bufferedReader().use { r ->
                val buf = CharArray(MAX_RESPONSE)
                var n = 0
                while (n < MAX_RESPONSE) { val k = r.read(buf, n, MAX_RESPONSE - n); if (k < 0) break; n += k }
                check(r.read() < 0) { "Response too large" }
                String(buf, 0, n)
            }
        } finally {
            conn.disconnect()
        }
    }

    @SuppressLint("MissingPermission") // checked just above the call
    private fun approximateLocation(): WeatherPlace? {
        if (context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return null
        val lm = context.getSystemService(LocationManager::class.java)
        val providers = buildList {
            add(LocationManager.NETWORK_PROVIDER); add(LocationManager.PASSIVE_PROVIDER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
        }
        val loc = providers
            .mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
            .maxByOrNull { it.time } ?: return null
        return WeatherPlace("", loc.latitude, loc.longitude)
    }

    companion object {
        private const val MAX_RESPONSE = 256 * 1024

        /** Parses an Open-Meteo forecast response (current + daily). */
        fun parse(json: String, place: String, now: Long = System.currentTimeMillis()): WeatherNow {
            val o = JSONObject(json)
            val cur = o.getJSONObject("current")
            val daily = o.getJSONObject("daily")
            return WeatherNow(
                tempC = cur.getDouble("temperature_2m"),
                code = cur.getInt("weather_code"),
                isDay = cur.optInt("is_day", 1) == 1,
                highC = daily.getJSONArray("temperature_2m_max").getDouble(0),
                lowC = daily.getJSONArray("temperature_2m_min").getDouble(0),
                place = place,
                fetchedAt = now,
            )
        }
    }
}
