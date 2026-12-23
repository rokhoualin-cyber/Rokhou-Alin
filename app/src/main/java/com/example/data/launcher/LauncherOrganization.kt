package com.example.data.launcher

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import com.example.data.iptv.IptvNetworkPool
import com.example.i18n.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

enum class AppSortMode {
    ALPHA,
    MOST_USED,
    RECENTLY_ADDED,
    MANUAL;

    fun label(lang: AppLanguage): String = when (this) {
        ALPHA -> when (lang) {
            AppLanguage.AR -> "أبجدي"
            AppLanguage.EN -> "A–Z"
            AppLanguage.FR -> "A–Z"
        }
        MOST_USED -> when (lang) {
            AppLanguage.AR -> "الأكثر استخداماً"
            AppLanguage.EN -> "Most Used"
            AppLanguage.FR -> "Plus utilisées"
        }
        RECENTLY_ADDED -> when (lang) {
            AppLanguage.AR -> "الأحدث إضافة"
            AppLanguage.EN -> "Recently Added"
            AppLanguage.FR -> "Récentes"
        }
        MANUAL -> when (lang) {
            AppLanguage.AR -> "ترتيب يدوي"
            AppLanguage.EN -> "Manual Order"
            AppLanguage.FR -> "Manuel"
        }
    }
}

data class AppFolder(
    val id: String,
    val name: String,
    val categoryKey: String,
    val packages: List<String> = emptyList()
)

object AppFolderDefaults {
    fun defaultFolders(lang: AppLanguage): List<AppFolder> = listOf(
        AppFolder("movies", when (lang) { AppLanguage.AR -> "أفلام ومسلسلات"; AppLanguage.EN -> "Movies & Series"; AppLanguage.FR -> "Films & Séries" }, "MOVIES"),
        AppFolder("sport", when (lang) { AppLanguage.AR -> "رياضة"; AppLanguage.EN -> "Sport"; AppLanguage.FR -> "Sport" }, "SPORT"),
        AppFolder("games", when (lang) { AppLanguage.AR -> "ألعاب"; AppLanguage.EN -> "Games"; AppLanguage.FR -> "Jeux" }, "GAMES"),
        AppFolder("music", when (lang) { AppLanguage.AR -> "موسيقى وراديو"; AppLanguage.EN -> "Music & Radio"; AppLanguage.FR -> "Musique & Radio" }, "MUSIC"),
        AppFolder("tools", when (lang) { AppLanguage.AR -> "أدوات"; AppLanguage.EN -> "Tools"; AppLanguage.FR -> "Outils" }, "TOOLS"),
        AppFolder("other", when (lang) { AppLanguage.AR -> "أخرى"; AppLanguage.EN -> "Other"; AppLanguage.FR -> "Autres" }, "OTHER")
    )

    fun parseFolders(json: String, lang: AppLanguage): List<AppFolder> {
        if (json.isBlank()) return defaultFolders(lang)
        return runCatching {
            val arr = JSONArray(json)
            val result = mutableListOf<AppFolder>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val name = obj.optString("name").trim()
                val cat = obj.optString("categoryKey", "OTHER").trim()
                if (id.isEmpty() || name.isEmpty()) continue
                val pkgsArr = obj.optJSONArray("packages") ?: JSONArray()
                val pkgs = mutableListOf<String>()
                for (j in 0 until pkgsArr.length()) {
                    val p = pkgsArr.optString(j).trim()
                    if (p.isNotEmpty() && p !in pkgs) pkgs.add(p)
                }
                result.add(AppFolder(id, name, cat, pkgs))
            }
            if (result.isEmpty()) defaultFolders(lang) else result
        }.getOrElse { defaultFolders(lang) }
    }

    fun serializeFolders(folders: List<AppFolder>): String {
        val arr = JSONArray()
        folders.forEach { f ->
            val obj = JSONObject()
            obj.put("id", f.id)
            obj.put("name", f.name)
            obj.put("categoryKey", f.categoryKey)
            val pkgsArr = JSONArray()
            f.packages.distinct().forEach { pkgsArr.put(it) }
            obj.put("packages", pkgsArr)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun suggestFolderId(app: InstalledAppInfo): String {
        val text = "${app.label} ${app.packageName}".lowercase()
        return when {
            listOf("netflix", "prime", "disney", "shahid", "hbo", "max", "osn", "starz", "plex", "kodi", "vlc", "mxplayer", "cinema", "movie", "film", "tv", "video", "youtube", "crunchyroll", "hulu", "peacock", "apple").any { text.contains(it) } -> "movies"
            listOf("sport", "bein", "tod", "dazn", "espn", "fifa", "nba", "football", "soccer").any { text.contains(it) } -> "sport"
            listOf("game", "play", "arcade", "roblox", "minecraft", "pubg", "cod", "chess", "puzzle").any { text.contains(it) } -> "games"
            listOf("music", "spotify", "deezer", "soundcloud", "radio", "anghami", "audio", "podcast", "quran").any { text.contains(it) } -> "music"
            listOf("setting", "chrome", "browser", "file", "manager", "clock", "calc", "camera", "gallery", "store", "market", "tool", "wifi", "vpn", "speed").any { text.contains(it) } -> "tools"
            else -> "other"
        }
    }

    fun parseUsageCounts(json: String): Map<String, Int> {
        if (json.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            val map = mutableMapOf<String, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optInt(k, 0).coerceAtLeast(0)
            }
            map
        }.getOrDefault(emptyMap())
    }

    fun serializeUsageCounts(counts: Map<String, Int>): String {
        val obj = JSONObject()
        counts.entries.sortedByDescending { it.value }.take(200).forEach { (k, v) ->
            if (k.isNotBlank() && v > 0) obj.put(k, v)
        }
        return obj.toString()
    }
}

data class DeviceResourceSnapshot(
    val totalRamMb: Long = 0L,
    val availableRamMb: Long = 0L,
    val totalStorageGb: Float = 0f,
    val availableStorageGb: Float = 0f,
    val appHeapUsedMb: Long = 0L,
    val appHeapMaxMb: Long = 0L,
    val tempCacheKb: Long = 0L,
    val isLowMemory: Boolean = false
)

object DeviceMonitorHelper {
    fun captureSnapshot(context: Context): DeviceResourceSnapshot {
        val (totalRam, availRam, lowMem) = runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            Triple(mi.totalMem / (1024L * 1024L), mi.availMem / (1024L * 1024L), mi.lowMemory)
        }.getOrDefault(Triple(0L, 0L, false))

        val (totalGb, availGb) = runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = (stat.blockCountLong * stat.blockSizeLong).toFloat() / (1024f * 1024f * 1024f)
            val avail = (stat.availableBlocksLong * stat.blockSizeLong).toFloat() / (1024f * 1024f * 1024f)
            total to avail
        }.getOrDefault(0f to 0f)

        val rt = Runtime.getRuntime()
        val heapUsed = ((rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)).coerceAtLeast(0L)
        val heapMax = (rt.maxMemory() / (1024L * 1024L)).coerceAtLeast(1L)

        val cacheKb = runCatching { dirSizeBytes(context.cacheDir) / 1024L }.getOrDefault(0L)

        return DeviceResourceSnapshot(
            totalRamMb = totalRam,
            availableRamMb = availRam,
            totalStorageGb = totalGb,
            availableStorageGb = availGb,
            appHeapUsedMb = heapUsed,
            appHeapMaxMb = heapMax,
            tempCacheKb = cacheKb,
            isLowMemory = lowMem
        )
    }

    private fun dirSizeBytes(dir: java.io.File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var sum = 0L
        dir.listFiles()?.forEach { child ->
            sum += if (child.isDirectory) dirSizeBytes(child) else child.length()
        }
        return sum
    }

    /**
     * Safely clears ONLY temporary app cache & in-memory drawable/icon caches.
     * NEVER touches Room DB, DataStore, IPTV subscriptions, favorites, history, or other apps.
     */
    fun safeCleanupTempCache(context: Context): Long {
        val beforeBytes = runCatching { dirSizeBytes(context.cacheDir) }.getOrDefault(0L)
        com.example.ui.components.SampledBackdropCache.clear()
        InstalledAppsRepository.clearIconCache()
        com.example.RokhouApplication.trimCoilMemoryCache(context, fullClear = true)
        runCatching { IptvNetworkPool.evictIdleConnections() }
        runCatching {
            context.cacheDir?.listFiles()?.forEach { child ->
                if (child.isFile) child.delete() else child.deleteRecursively()
            }
            context.cacheDir?.mkdirs()
        }
        val afterBytes = runCatching { dirSizeBytes(context.cacheDir) }.getOrDefault(0L)
        return ((beforeBytes - afterBytes) / 1024L).coerceAtLeast(0L)
    }
}

object SystemControlShortcuts {
    private fun openAction(context: Context, action: String, fallback: String? = null): Boolean {
        val primary = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        val ok = runCatching {
            context.startActivity(primary)
            true
        }.getOrDefault(false)
        if (ok) return true
        if (!fallback.isNullOrBlank()) {
            return runCatching {
                context.startActivity(Intent(fallback).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
                true
            }.getOrDefault(false)
        }
        return false
    }

    fun openWifiSettings(context: Context): Boolean =
        openAction(context, Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_SETTINGS)

    fun openBluetoothSettings(context: Context): Boolean =
        openAction(context, Settings.ACTION_BLUETOOTH_SETTINGS, Settings.ACTION_SETTINGS)

    fun openSoundSettings(context: Context): Boolean =
        openAction(context, Settings.ACTION_SOUND_SETTINGS, Settings.ACTION_SETTINGS)

    fun openDisplaySettings(context: Context): Boolean =
        openAction(context, Settings.ACTION_DISPLAY_SETTINGS, Settings.ACTION_SETTINGS)

    fun openDeviceInfo(context: Context): Boolean =
        openAction(context, Settings.ACTION_DEVICE_INFO_SETTINGS, Settings.ACTION_SETTINGS)

    fun openSystemSettings(context: Context): Boolean =
        openAction(context, Settings.ACTION_SETTINGS)
}

data class WeatherSnapshot(
    val cityName: String,
    val temperatureC: Double,
    val conditionCode: Int,
    val fetchedAtMillis: Long
) {
    fun isStale(nowMillis: Long = System.currentTimeMillis()): Boolean =
        nowMillis - fetchedAtMillis > 90 * 60 * 1000L

    fun conditionLabel(lang: AppLanguage): String = when (conditionCode) {
        0 -> when (lang) { AppLanguage.AR -> "صافي"; AppLanguage.EN -> "Clear"; AppLanguage.FR -> "Clair" }
        1, 2, 3 -> when (lang) { AppLanguage.AR -> "غائم جزئياً"; AppLanguage.EN -> "Partly cloudy"; AppLanguage.FR -> "Nuageux" }
        45, 48 -> when (lang) { AppLanguage.AR -> "ضباب"; AppLanguage.EN -> "Fog"; AppLanguage.FR -> "Brouillard" }
        51, 53, 55, 61, 63, 65, 80, 81, 82 -> when (lang) { AppLanguage.AR -> "ممطر"; AppLanguage.EN -> "Rain"; AppLanguage.FR -> "Pluie" }
        71, 73, 75, 85, 86 -> when (lang) { AppLanguage.AR -> "ثلوج"; AppLanguage.EN -> "Snow"; AppLanguage.FR -> "Neige" }
        95, 96, 99 -> when (lang) { AppLanguage.AR -> "عاصفة"; AppLanguage.EN -> "Storm"; AppLanguage.FR -> "Orage" }
        else -> when (lang) { AppLanguage.AR -> "معتدل"; AppLanguage.EN -> "Mild"; AppLanguage.FR -> "Doux" }
    }
}

object WeatherService {
    suspend fun fetchForCity(city: String): Result<WeatherSnapshot> = withContext(Dispatchers.IO) {
        val cleanCity = city.trim()
        if (cleanCity.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Empty city"))
        }
        runCatching {
            val encoded = URLEncoder.encode(cleanCity, "UTF-8")
            val geoJson = httpGet("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json")
            val geoRoot = JSONObject(geoJson)
            val results = geoRoot.optJSONArray("results")
            if (results == null || results.length() == 0) {
                throw IllegalStateException("City not found")
            }
            val first = results.getJSONObject(0)
            val lat = first.getDouble("latitude")
            val lon = first.getDouble("longitude")
            val resolvedName = first.optString("name", cleanCity).ifBlank { cleanCity }

            val wxJson = httpGet("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&timezone=auto")
            val current = JSONObject(wxJson).getJSONObject("current")
            WeatherSnapshot(
                cityName = resolvedName,
                temperatureC = current.getDouble("temperature_2m"),
                conditionCode = current.optInt("weather_code", 0),
                fetchedAtMillis = System.currentTimeMillis()
            )
        }
    }

    private fun httpGet(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6_000
            readTimeout = 6_000
            setRequestProperty("User-Agent", "ROKHOU-World-Launcher/1.0")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
