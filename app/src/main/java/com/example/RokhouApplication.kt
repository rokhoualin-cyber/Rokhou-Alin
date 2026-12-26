package com.example

import android.app.ActivityManager
import android.app.Application
import android.content.ComponentCallbacks2
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.iptv.SubscriptionRepository
import com.example.data.local.RokhouDatabase
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.services.AdminRepository
import com.example.data.services.BackupManager
import com.example.data.services.InternetQrRelayClient
import com.example.data.services.QuranService
import com.example.data.services.RadioDirectoryService
import com.example.data.services.StoreAndLicenseRepository
import com.example.data.services.UpdateManager
import com.example.data.services.WorldStremioService
import com.example.ui.components.SampledBackdropCache

import android.util.Log
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RokhouApplication : Application(), ImageLoaderFactory {
    @Volatile
    private var sharedImageLoader: ImageLoader? = null

    private val appExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.w("RokhouApplication", "Background task error", throwable)
    }
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + appExceptionHandler)
    private val networkTimeoutSec = AtomicInteger(15)

    val database: RokhouDatabase by lazy { RokhouDatabase.getInstance(this) }
    val preferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(this) }
    val subscriptionRepository: SubscriptionRepository by lazy {
        SubscriptionRepository(
            context = this,
            dao = database.dao(),
            timeoutSecondsProvider = { networkTimeoutSec.get() }
        )
    }
    val backupManager: BackupManager by lazy {
        BackupManager(this, database.dao(), preferencesRepository)
    }
    val storeRepository: StoreAndLicenseRepository by lazy {
        StoreAndLicenseRepository(database.dao())
    }
    val adminRepository: AdminRepository by lazy { AdminRepository() }
    val updateManager: UpdateManager by lazy { UpdateManager(this) }
    val worldStremioService: WorldStremioService by lazy { WorldStremioService() }
    val radioDirectoryService: RadioDirectoryService by lazy { RadioDirectoryService() }
    val quranService: QuranService by lazy { QuranService() }
    val internetQrRelayClient: InternetQrRelayClient by lazy { InternetQrRelayClient() }

    override fun onCreate() {
        super.onCreate()
        val activityManager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        com.example.data.iptv.IptvNetworkPool.configureForLowRam(activityManager.isLowRamDevice)
        val legacyPrefs = getSharedPreferences("rokhou_subscriptions", MODE_PRIVATE)
        val hasUnmigratedLegacy = !legacyPrefs.getBoolean("migrated_to_room", false) && (
            !legacyPrefs.getString("subscriptions", null).isNullOrBlank() ||
                !legacyPrefs.getString("subscriptions_json", null).isNullOrBlank() ||
                !legacyPrefs.getString("items", null).isNullOrBlank()
            )
        if (hasUnmigratedLegacy) {
            appScope.launch {
                subscriptionRepository.migrateLegacySharedPreferencesIfNeeded()
            }
        }
        appScope.launch {
            preferencesRepository.settingsFlow.collect { settings ->
                networkTimeoutSec.set(settings.networkTimeoutSec)
            }
        }
    }

    override fun newImageLoader(): ImageLoader {
        // Keep one process-wide loader and use a smaller memory budget on low-RAM devices.
        return sharedImageLoader ?: synchronized(this) {
            sharedImageLoader ?: run {
                val activityManager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
                val cachePercent = if (activityManager.isLowRamDevice) 0.06 else 0.10
                ImageLoader.Builder(this)
                    .okHttpClient { com.example.data.iptv.IptvNetworkPool.createSharedImageClient() }
                    .memoryCache {
                        MemoryCache.Builder(this)
                            .maxSizePercent(cachePercent)
                            .build()
                    }
                    .diskCache {
                        DiskCache.Builder()
                            .directory(cacheDir.resolve("rokhou_image_cache"))
                            .maxSizeBytes(48L * 1024L * 1024L)
                            .build()
                    }
                    .allowRgb565(true)
                    .crossfade(false)
                    .build()
                    .also { sharedImageLoader = it }
            }
        }
    }

    private fun trimAppCaches() {
        SampledBackdropCache.clear()
        com.example.data.launcher.InstalledAppsRepository.clearIconCache()
        com.example.data.iptv.IptvNetworkPool.evictIdleConnections()
        sharedImageLoader?.memoryCache?.clear()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // React to moderate/critical pressure as well as the app moving to background.
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            trimAppCaches()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        SampledBackdropCache.clear()
        com.example.data.launcher.InstalledAppsRepository.clearIconCache()
        com.example.data.iptv.IptvNetworkPool.evictIdleConnections()
        sharedImageLoader?.memoryCache?.clear()
    }

    companion object {
        fun detectLowRamDevice(context: android.content.Context): Boolean {
            val am = context.getSystemService(ACTIVITY_SERVICE) as? ActivityManager ?: return false
            return am.isLowRamDevice || am.memoryClass <= 128
        }

        fun trimCoilMemoryCache(context: android.content.Context, fullClear: Boolean = false) {
            val app = context.applicationContext as? RokhouApplication
            val cache = app?.sharedImageLoader?.memoryCache
            if (cache != null) {
                if (fullClear) {
                    cache.clear()
                } else {
                    cache.trimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
                }
            }
            SampledBackdropCache.clear()
            if (fullClear) {
                com.example.data.launcher.InstalledAppsRepository.clearIconCache()
            }
        }
    }
}
