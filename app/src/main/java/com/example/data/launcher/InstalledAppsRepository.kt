package com.example.data.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val activityName: String,
    val isTvApp: Boolean,
    val isSystemApp: Boolean
)

/**
 * Official zero-permission Android PackageManager launcher repository.
 * Uses <queries> intent filters for MAIN/LAUNCHER and MAIN/LEANBACK_LAUNCHER apps
 * without requiring QUERY_ALL_PACKAGES.
 */
object InstalledAppsRepository {
    private const val MAX_ICON_CACHE_KB_NORMAL = 4 * 1024 // 4 MB strict RAM cap
    private const val MAX_ICON_CACHE_KB_LOW_RAM = 2 * 1024 // 2 MB cap on low-RAM TV boxes

    @Volatile
    private var activeMaxKb: Int = MAX_ICON_CACHE_KB_NORMAL

    private val iconCache = object : LruCache<String, ImageBitmap>(MAX_ICON_CACHE_KB_NORMAL) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return ((value.width * value.height * 4) / 1024).coerceAtLeast(1)
        }
    }

    fun configureForLowRam(isLowRam: Boolean) {
        val targetKb = if (isLowRam) MAX_ICON_CACHE_KB_LOW_RAM else MAX_ICON_CACHE_KB_NORMAL
        activeMaxKb = targetKb
        iconCache.resize(targetKb)
        if (isLowRam) {
            iconCache.trimToSize(targetKb)
        }
    }

    fun maxIconCacheKb(): Int = activeMaxKb

    fun clearIconCache() {
        iconCache.evictAll()
    }

    @Suppress("DEPRECATION")
    suspend fun loadInstalledApps(context: Context): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val byPkg = LinkedHashMap<String, InstalledAppInfo>()

        val leanbackIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        val leanbackResolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(leanbackIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                pm.queryIntentActivities(leanbackIntent, 0)
            }
        }.getOrDefault(emptyList())

        for (ri in leanbackResolved) {
            val ai = ri.activityInfo ?: continue
            val pkg = ai.packageName ?: continue
            if (pkg == selfPkg || byPkg.containsKey(pkg)) continue
            val label = runCatching { ri.loadLabel(pm).toString() }.getOrDefault(pkg).ifBlank { pkg }
            val isSys = (ai.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            byPkg[pkg] = InstalledAppInfo(
                packageName = pkg,
                label = label,
                activityName = ai.name.orEmpty(),
                isTvApp = true,
                isSystemApp = isSys
            )
        }

        val mobileResolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                pm.queryIntentActivities(launcherIntent, 0)
            }
        }.getOrDefault(emptyList())

        for (ri in mobileResolved) {
            val ai = ri.activityInfo ?: continue
            val pkg = ai.packageName ?: continue
            if (pkg == selfPkg || byPkg.containsKey(pkg)) continue
            val label = runCatching { ri.loadLabel(pm).toString() }.getOrDefault(pkg).ifBlank { pkg }
            val isSys = (ai.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            byPkg[pkg] = InstalledAppInfo(
                packageName = pkg,
                label = label,
                activityName = ai.name.orEmpty(),
                isTvApp = false,
                isSystemApp = isSys
            )
        }

        byPkg.values.sortedBy { it.label.lowercase() }
    }

    suspend fun getAppIcon(context: Context, packageName: String, sizePx: Int = 96): ImageBitmap? {
        iconCache.get(packageName)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                val bitmap = drawableToBitmap(drawable, sizePx)
                val imageBitmap = bitmap.asImageBitmap()
                iconCache.put(packageName, imageBitmap)
                imageBitmap
            }.getOrNull()
        }
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null &&
            drawable.bitmap.width <= sizePx * 2 && drawable.bitmap.height <= sizePx * 2
        ) {
            return Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true)
        }
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bmp
    }

    @Suppress("DEPRECATION")
    fun isDefaultHomeLauncher(context: Context): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
            } else {
                context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            resolved?.activityInfo?.packageName == context.packageName
        }.getOrDefault(false)
    }

    fun openHomeSettings(context: Context): Boolean {
        val candidates = listOf(
            Intent(Settings.ACTION_HOME_SETTINGS),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val started = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (started) return true
        }
        return false
    }

    fun launchApp(context: Context, packageName: String, preferTv: Boolean = false): Boolean {
        val pm = context.packageManager
        val intent = (if (preferTv) pm.getLeanbackLaunchIntentForPackage(packageName) else null)
            ?: pm.getLaunchIntentForPackage(packageName)
            ?: pm.getLeanbackLaunchIntentForPackage(packageName)
            ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openAppInfo(context: Context, packageName: String): Boolean {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
