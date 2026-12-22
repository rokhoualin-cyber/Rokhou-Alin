package com.example.data.services

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.iptv.M3uParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class StremioCatalogRef(
    val type: String,
    val id: String,
    val name: String
)

data class StremioManifestSummary(
    val addonId: String,
    val name: String,
    val version: String,
    val description: String,
    val manifestUrl: String,
    val baseUrl: String,
    val types: List<String>,
    val catalogs: List<StremioCatalogRef>
)

data class StremioMetaItem(
    val id: String,
    val type: String,
    val name: String,
    val posterUrl: String,
    val description: String,
    val releaseInfo: String
)

data class StremioStreamOption(
    val title: String,
    val url: String,
    val infoHash: String = ""
)

data class StreamingPlatformEntry(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val packageNames: List<String>,
    val officialUrl: String,
    val isInstalled: Boolean = false,
    val installedPackage: String? = null
)

data class OpenWorldStream(
    val id: String,
    val title: String,
    val group: String,
    val streamUrl: String,
    val logoUrl: String = "",
    val categoryLabel: String = "Gratuit / Ouvert"
)

data class OpenPublicPlaylistPreset(
    val id: String,
    val label: String,
    val description: String,
    val m3uUrl: String
)

class WorldStremioService(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    fun normalizeManifestUrl(rawInput: String): String {
        val trimmed = rawInput.trim()
        val withHttp = when {
            trimmed.startsWith("stremio://", ignoreCase = true) ->
                "https://" + trimmed.removePrefix("stremio://").removePrefix("STREMIO://")
            trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            else -> "https://$trimmed"
        }
        return if (withHttp.endsWith("/manifest.json", ignoreCase = true)) {
            withHttp
        } else {
            withHttp.trimEnd('/') + "/manifest.json"
        }
    }

    suspend fun fetchAddonManifest(rawUrl: String): Result<StremioManifestSummary> = withContext(Dispatchers.IO) {
        try {
            val manifestUrl = normalizeManifestUrl(rawUrl)
            val baseUrl = manifestUrl.removeSuffix("/manifest.json").trimEnd('/')
            val req = Request.Builder()
                .url(manifestUrl)
                .header("Accept", "application/json")
                .header("User-Agent", "RokhouDigitalPro/3.0")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("HTTP ${resp.code}: ${resp.message}"))
                }
                val body = resp.body?.string().orEmpty()
                parseManifestJson(body, manifestUrl, baseUrl)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parseManifestJson(jsonText: String, manifestUrl: String, baseUrl: String): Result<StremioManifestSummary> {
        return try {
            val obj = JSONObject(jsonText)
            val id = obj.optString("id").ifBlank { return Result.failure(IllegalArgumentException("Manifeste Stremio invalide (id manquant)")) }
            val name = obj.optString("name").ifBlank { id }
            val version = obj.optString("version", "1.0.0")
            val description = obj.optString("description", "")

            val typesArr = obj.optJSONArray("types")
            val types = buildList {
                if (typesArr != null) {
                    for (i in 0 until typesArr.length()) {
                        add(typesArr.optString(i))
                    }
                }
            }

            val catalogsArr = obj.optJSONArray("catalogs")
            val catalogs = buildList {
                if (catalogsArr != null) {
                    for (i in 0 until catalogsArr.length()) {
                        val c = catalogsArr.optJSONObject(i) ?: continue
                        val cType = c.optString("type")
                        val cId = c.optString("id")
                        if (cType.isNotBlank() && cId.isNotBlank()) {
                            add(
                                StremioCatalogRef(
                                    type = cType,
                                    id = cId,
                                    name = c.optString("name").ifBlank { "$cType ($cId)" }
                                )
                            )
                        }
                    }
                }
            }

            Result.success(
                StremioManifestSummary(
                    addonId = id,
                    name = name,
                    version = version,
                    description = description,
                    manifestUrl = manifestUrl,
                    baseUrl = baseUrl,
                    types = types,
                    catalogs = catalogs
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchCatalog(baseUrl: String, type: String, catalogId: String): Result<List<StremioMetaItem>> =
        withContext(Dispatchers.IO) {
            try {
                val url = "${baseUrl.trimEnd('/')}/catalog/${enc(type)}/${enc(catalogId)}.json"
                val req = Request.Builder().url(url).header("Accept", "application/json").build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("HTTP ${resp.code}"))
                    }
                    val obj = JSONObject(resp.body?.string().orEmpty())
                    val metas = obj.optJSONArray("metas")
                    val list = buildList {
                        if (metas != null) {
                            for (i in 0 until metas.length()) {
                                val m = metas.optJSONObject(i) ?: continue
                                val id = m.optString("id")
                                val title = m.optString("name")
                                if (id.isNotBlank() && title.isNotBlank()) {
                                    add(
                                        StremioMetaItem(
                                            id = id,
                                            type = m.optString("type", type),
                                            name = title,
                                            posterUrl = m.optString("poster"),
                                            description = m.optString("description"),
                                            releaseInfo = m.optString("releaseInfo")
                                        )
                                    )
                                }
                            }
                        }
                    }
                    Result.success(list)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun fetchStreams(baseUrl: String, type: String, itemId: String): Result<List<StremioStreamOption>> =
        withContext(Dispatchers.IO) {
            try {
                val url = "${baseUrl.trimEnd('/')}/stream/${enc(type)}/${enc(itemId)}.json"
                val req = Request.Builder().url(url).header("Accept", "application/json").build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("HTTP ${resp.code}"))
                    }
                    val obj = JSONObject(resp.body?.string().orEmpty())
                    val streams = obj.optJSONArray("streams")
                    val list = buildList {
                        if (streams != null) {
                            for (i in 0 until streams.length()) {
                                val s = streams.optJSONObject(i) ?: continue
                                val streamUrl = s.optString("url")
                                val infoHash = s.optString("infoHash")
                                val title = s.optString("title")
                                    .ifBlank { s.optString("name") }
                                    .ifBlank { "Flux #${i + 1}" }
                                if (streamUrl.isNotBlank() || infoHash.isNotBlank()) {
                                    add(StremioStreamOption(title = title, url = streamUrl, infoHash = infoHash))
                                }
                            }
                        }
                    }
                    Result.success(list)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun inspectCompatiblePlatforms(context: Context): List<StreamingPlatformEntry> {
        val pm = context.packageManager
        val definitions = listOf(
            StreamingPlatformEntry(
                id = "stremio",
                name = "Stremio",
                category = "Addons & Catalogue",
                description = "Extensions JSON manifest.json, catalogues multi-sources et métadonnées.",
                packageNames = listOf("com.stremio.one", "com.stremio"),
                officialUrl = "https://www.stremio.com/"
            ),
            StreamingPlatformEntry(
                id = "vlc",
                name = "VLC Media Player",
                category = "Lecteur Universel",
                description = "Lecture externe HLS, DASH, MKV, TS et flux réseau.",
                packageNames = listOf("org.videolan.vlc"),
                officialUrl = "https://www.videolan.org/vlc/download-android.html"
            ),
            StreamingPlatformEntry(
                id = "kodi",
                name = "Kodi",
                category = "Media Center",
                description = "Centre multimédia extensible pour salon et Android TV.",
                packageNames = listOf("org.xbmc.kodi"),
                officialUrl = "https://kodi.tv/"
            ),
            StreamingPlatformEntry(
                id = "jellyfin",
                name = "Jellyfin",
                category = "Serveur Personnel",
                description = "Diffusion de bibliothèque média personnelle auto-hébergée.",
                packageNames = listOf("org.jellyfin.mobile", "org.jellyfin.androidtv"),
                officialUrl = "https://jellyfin.org/"
            ),
            StreamingPlatformEntry(
                id = "plex",
                name = "Plex",
                category = "Serveur & VOD",
                description = "Accès aux serveurs médias domestiques et chaînes gratuites.",
                packageNames = listOf("com.plexapp.android"),
                officialUrl = "https://www.plex.tv/"
            ),
            StreamingPlatformEntry(
                id = "mxplayer",
                name = "MX Player",
                category = "Lecteur Externe",
                description = "Décodage matériel multi-cœurs sélectionnable comme lecteur externe.",
                packageNames = listOf("com.mxtech.videoplayer.ad", "com.mxtech.videoplayer.pro"),
                officialUrl = "https://play.google.com/store/apps/details?id=com.mxtech.videoplayer.ad"
            )
        )

        return definitions.map { entry ->
            val foundPkg = entry.packageNames.firstOrNull { pkg ->
                try {
                    pm.getLaunchIntentForPackage(pkg) != null
                } catch (_: Exception) {
                    false
                }
            }
            entry.copy(isInstalled = foundPkg != null, installedPackage = foundPkg)
        }
    }

    fun inspectStreamingPlatformShortcuts(context: Context): List<StreamingPlatformEntry> {
        val pm = context.packageManager
        val definitions = listOf(
            StreamingPlatformEntry(
                id = "netflix",
                name = "Netflix",
                category = "SVOD Cinéma & Séries",
                description = "Raccourci officiel vers l'application Netflix (si installée) ou le portail web.",
                packageNames = listOf("com.netflix.mediaclient", "com.netflix.ninja"),
                officialUrl = "https://www.netflix.com/"
            ),
            StreamingPlatformEntry(
                id = "prime_video",
                name = "Prime Video",
                category = "SVOD Amazon",
                description = "Raccourci vers Prime Video sur mobile, tablette ou Android TV.",
                packageNames = listOf("com.amazon.avod.thirdpartyclient", "com.amazon.amazonvideo.livingroom"),
                officialUrl = "https://www.primevideo.com/"
            ),
            StreamingPlatformEntry(
                id = "disney_plus",
                name = "Disney+",
                category = "Famille & Cinéma",
                description = "Raccourci vers Disney+ (Disney, Pixar, Marvel, Star Wars, NatGeo).",
                packageNames = listOf("com.disney.disneyplus"),
                officialUrl = "https://www.disneyplus.com/"
            ),
            StreamingPlatformEntry(
                id = "shahid",
                name = "Shahid",
                category = "Séries & Direct Arabe",
                description = "Raccourci officiel vers Shahid VIP (MBC).",
                packageNames = listOf("net.mbc.shahid", "com.shahid.tv", "com.mbc.shahid"),
                officialUrl = "https://shahid.mbc.net/"
            ),
            StreamingPlatformEntry(
                id = "starzplay",
                name = "STARZPLAY",
                category = "Cinéma, Séries & Sport",
                description = "Raccourci officiel vers STARZPLAY Arabia.",
                packageNames = listOf("com.parsifal.starzplay", "com.starzplay.arabia"),
                officialUrl = "https://starzplay.com/"
            ),
            StreamingPlatformEntry(
                id = "osn_plus",
                name = "OSN+",
                category = "Cinéma & HBO MENA",
                description = "Raccourci officiel vers OSN+.",
                packageNames = listOf("com.osn.go", "com.osnplus.app"),
                officialUrl = "https://osnplus.com/"
            ),
            StreamingPlatformEntry(
                id = "tod",
                name = "TOD",
                category = "Sport & Divertissement",
                description = "Raccourci officiel vers TOD (beIN MEDIA GROUP).",
                packageNames = listOf("com.tod.tv", "com.bein.tod"),
                officialUrl = "https://www.tod.tv/"
            ),
            StreamingPlatformEntry(
                id = "max",
                name = "Max",
                category = "HBO & Warner",
                description = "Raccourci vers la plateforme Max sur mobile ou TV.",
                packageNames = listOf("com.wbd.stream", "com.hbo.hbonow"),
                officialUrl = "https://www.max.com/"
            ),
            StreamingPlatformEntry(
                id = "apple_tv",
                name = "Apple TV",
                category = "Apple Originals",
                description = "Raccourci vers Apple TV (Android TV ou portail web officiel).",
                packageNames = listOf("com.apple.atve.androidtv.appletv", "com.apple.atve.sony.appletv", "com.apple.atve.amazon.appletv"),
                officialUrl = "https://tv.apple.com/"
            ),
            StreamingPlatformEntry(
                id = "paramount_plus",
                name = "Paramount+",
                category = "Cinéma & TV",
                description = "Raccourci officiel vers Paramount+.",
                packageNames = listOf("com.cbs.ott", "com.cbs.app"),
                officialUrl = "https://www.paramountplus.com/"
            ),
            StreamingPlatformEntry(
                id = "hulu",
                name = "Hulu",
                category = "Séries & Direct US",
                description = "Raccourci vers Hulu (si disponible sur l'appareil).",
                packageNames = listOf("com.hulu.plus", "com.hulu.livingroomplus"),
                officialUrl = "https://www.hulu.com/"
            ),
            StreamingPlatformEntry(
                id = "peacock",
                name = "Peacock",
                category = "NBCUniversal",
                description = "Raccourci vers Peacock TV.",
                packageNames = listOf("com.peacocktv.peacockandroid"),
                officialUrl = "https://www.peacocktv.com/"
            ),
            StreamingPlatformEntry(
                id = "crunchyroll",
                name = "Crunchyroll",
                category = "Anime & Manga",
                description = "Raccourci officiel vers Crunchyroll.",
                packageNames = listOf("com.crunchyroll.crunchyroid"),
                officialUrl = "https://www.crunchyroll.com/"
            ),
            StreamingPlatformEntry(
                id = "youtube",
                name = "YouTube",
                category = "Vidéo & Directs",
                description = "Raccourci vers YouTube mobile ou YouTube for Android TV.",
                packageNames = listOf("com.google.android.youtube", "com.google.android.youtube.tv"),
                officialUrl = "https://www.youtube.com/"
            )
        )

        return definitions.map { entry ->
            val foundPkg = entry.packageNames.firstOrNull { pkg ->
                try {
                    pm.getLeanbackLaunchIntentForPackage(pkg) != null || pm.getLaunchIntentForPackage(pkg) != null
                } catch (_: Exception) {
                    false
                }
            }
            entry.copy(isInstalled = foundPkg != null, installedPackage = foundPkg)
        }
    }

    fun launchOrOpenPlatform(context: Context, entry: StreamingPlatformEntry): Result<String> {
        return try {
            val pm = context.packageManager
            val candidatePkg = entry.installedPackage
                ?: entry.packageNames.firstOrNull { pkg ->
                    try {
                        pm.getLeanbackLaunchIntentForPackage(pkg) != null || pm.getLaunchIntentForPackage(pkg) != null
                    } catch (_: Exception) {
                        false
                    }
                }
            val launchIntent = candidatePkg?.let { pkg ->
                pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg)
            }
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                Result.success("تم فتح تطبيق ${entry.name} الرسمي")
            } else {
                val url = entry.officialUrl.trim()
                require(url.startsWith("https://")) { "الرابط الرسمي يجب أن يكون HTTPS" }
                val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
                Result.success("تم فتح الصفحة الرسمية لـ ${entry.name}")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Public, freely accessible IPTV-org directories.
     * Only the selected playlist is fetched; parsing stays capped to keep TV/mobile memory use low.
     */
    val openPublicPlaylists: List<OpenPublicPlaylistPreset> = listOf(
        OpenPublicPlaylistPreset(
            id = "open_world",
            label = "العالم كله • Worldwide",
            description = "القائمة العالمية المفتوحة من دليل iptv-org",
            m3uUrl = "https://iptv-org.github.io/iptv/regions/ww.m3u"
        ),
        OpenPublicPlaylistPreset(
            id = "open_dz",
            label = "الجزائر",
            description = "القنوات المفتوحة المدرجة للجزائر في iptv-org",
            m3uUrl = "https://iptv-org.github.io/iptv/countries/dz.m3u"
        ),
        OpenPublicPlaylistPreset(
            id = "open_maghreb",
            label = "المغرب العربي",
            description = "قنوات المنطقة المغاربية المفتوحة",
            m3uUrl = "https://iptv-org.github.io/iptv/regions/maghreb.m3u"
        ),
        OpenPublicPlaylistPreset(
            id = "open_mena",
            label = "الشرق الأوسط وشمال أفريقيا",
            description = "قنوات MENA المفتوحة",
            m3uUrl = "https://iptv-org.github.io/iptv/regions/mena.m3u"
        ),
        OpenPublicPlaylistPreset(
            id = "open_ar",
            label = "قنوات عربية",
            description = "دليل iptv-org • القنوات الناطقة بالعربية",
            m3uUrl = "https://iptv-org.github.io/iptv/languages/arb.m3u"
        ),
        OpenPublicPlaylistPreset(
            id = "open_fr",
            label = "قنوات فرنسية",
            description = "دليل iptv-org • القنوات الناطقة بالفرنسية",
            m3uUrl = "https://iptv-org.github.io/iptv/languages/fra.m3u"
        ),
        OpenPublicPlaylistPreset(
            id = "open_en",
            label = "قنوات إنجليزية",
            description = "دليل iptv-org • القنوات الناطقة بالإنجليزية",
            m3uUrl = "https://iptv-org.github.io/iptv/languages/eng.m3u"
        ),
        OpenPublicPlaylistPreset(
            id = "open_news",
            label = "أخبار العالم",
            description = "القنوات الإخبارية المفتوحة",
            m3uUrl = "https://iptv-org.github.io/iptv/categories/news.m3u"
        ),
        OpenPublicPlaylistPreset(
            id = "open_sports",
            label = "رياضة مفتوحة",
            description = "القنوات الرياضية المفتوحة",
            m3uUrl = "https://iptv-org.github.io/iptv/categories/sports.m3u"
        ),
        OpenPublicPlaylistPreset(
            id = "open_doc",
            label = "وثائقيات",
            description = "قنوات وثائقية مفتوحة",
            m3uUrl = "https://iptv-org.github.io/iptv/categories/documentary.m3u"
        )
    )

    suspend fun fetchOpenPublicStreams(
        playlistUrl: String,
        m3uParser: M3uParser = M3uParser(http)
    ): Result<List<OpenWorldStream>> = withContext(Dispatchers.IO) {
        try {
            val parsed = m3uParser.parseFromUrl(
                subId = 0L,
                url = playlistUrl,
                limit = 150,
                timeoutSec = 15
            )
            val streams = parsed.channels.map { ch ->
                OpenWorldStream(
                    id = ch.id,
                    title = ch.name,
                    group = ch.category,
                    streamUrl = ch.streamUrl,
                    logoUrl = ch.logoUrl,
                    categoryLabel = "GRATUIT / OUVERT"
                )
            }
            Result.success(streams)
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(e.localizedMessage ?: "Annuaire public M3U inaccessible", e)
            )
        }
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
}
