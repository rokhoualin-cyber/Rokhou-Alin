package com.example.data.services

import com.example.data.local.RadioStationEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class RadioDirectoryService(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    /**
     * Fetches official public Quran Radio stations from mp3quran.net v3 API.
     */
    suspend fun fetchQuranRadios(languageCode: String = "fr"): Result<List<RadioStationEntity>> =
        withContext(Dispatchers.IO) {
            try {
                val apiLang = when (languageCode.lowercase()) {
                    "ar" -> "ar"
                    "en" -> "eng"
                    else -> "fr"
                }
                val url = "https://mp3quran.net/api/v3/radios?language=$apiLang"
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("User-Agent", "RokhouDigitalPro/3.0")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("API Radios Coran HTTP ${resp.code}"))
                    }
                    val body = resp.body?.string().orEmpty()
                    parseMp3QuranRadiosJson(body)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun parseMp3QuranRadiosJson(jsonText: String): Result<List<RadioStationEntity>> {
        return try {
            val root = JSONObject(jsonText)
            val arr = root.optJSONArray("radios")
                ?: return Result.failure(IllegalStateException("Format réponse Radios Coran invalide"))
            val stations = buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val id = item.optString("id").ifBlank { "${i + 1}" }
                    val name = item.optString("name").trim()
                    val streamUrl = item.optString("url").trim()
                    if (name.isNotBlank() && streamUrl.startsWith("http", ignoreCase = true)) {
                        add(
                            RadioStationEntity(
                                id = "quran_radio_$id",
                                name = name,
                                streamUrl = streamUrl,
                                country = "SA",
                                category = "Coran",
                                isQuranRadio = true
                            )
                        )
                    }
                }
            }
            Result.success(stations)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Searches public world radio stations via radio-browser.info open community API.
     */
    suspend fun searchWorldRadios(query: String, countryCode: String? = null): Result<List<RadioStationEntity>> =
        withContext(Dispatchers.IO) {
            try {
                val q = URLEncoder.encode(query.trim(), "UTF-8")
                val cc = countryCode?.takeIf { it.isNotBlank() }?.let { "&countrycode=${URLEncoder.encode(it, "UTF-8")}" }.orEmpty()
                val url = "https://de1.api.radio-browser.info/json/stations/search?name=$q$cc&limit=30&hidebroken=true"
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("User-Agent", "RokhouDigitalPro/3.0")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("API Radio Mondiale HTTP ${resp.code}"))
                    }
                    val arr = JSONArray(resp.body?.string().orEmpty())
                    val list = buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val uuid = obj.optString("stationuuid").ifBlank { "rb_$i" }
                            val name = obj.optString("name").trim()
                            val stream = obj.optString("url_resolved").ifBlank { obj.optString("url") }.trim()
                            val ccVal = obj.optString("countrycode").uppercase()
                            val tags = obj.optString("tags").split(",").firstOrNull()?.trim().orEmpty().ifBlank { "Radio FM" }
                            val icon = obj.optString("favicon")
                            if (name.isNotBlank() && stream.startsWith("http", ignoreCase = true)) {
                                add(
                                    RadioStationEntity(
                                        id = "world_radio_$uuid",
                                        name = name,
                                        streamUrl = stream,
                                        country = ccVal,
                                        category = tags,
                                        logoUrl = icon,
                                        isQuranRadio = tags.contains("quran", true) || name.contains("quran", true) || name.contains("coran", true)
                                    )
                                )
                            }
                        }
                    }
                    Result.success(list)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
