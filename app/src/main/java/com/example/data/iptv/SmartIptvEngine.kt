package com.example.data.iptv

import com.example.data.local.SubscriptionType
import kotlinx.coroutines.flow.StateFlow

/**
 * Single orchestration entry point for subscription intake, lightweight verification
 * and full catalog synchronization. Network/provider-specific work remains in
 * SubscriptionRepository and the three protocol clients.
 */
data class SmartSubscriptionDetection(
    val type: SubscriptionType?,
    val confidence: Float,
    val reason: String,
    val requiresUserChoice: Boolean
)

class SmartIptvEngine(
    private val repository: SubscriptionRepository
) {
    val syncProgress: StateFlow<SyncProgress>
        get() = repository.syncProgress

    /**
     * Detects only what can be inferred safely. A plain host URL is ambiguous
     * unless Xtream credentials or a Stalker portal/MAC identify the protocol.
     */
    fun detectSubscription(
        input: String,
        username: String = "",
        password: String = "",
        macAddress: String = ""
    ): SmartSubscriptionDetection {
        val value = input.trim()
        val lower = value.lowercase()
        val hasMac = macAddress.isNotBlank()
        val isStalkerPath = lower.contains("/stalker_portal") ||
            lower.contains("/portal.php") ||
            lower.contains("/c/portal")
        val isPlaylist = lower.substringBefore('?').endsWith(".m3u") ||
            lower.substringBefore('?').endsWith(".m3u8") ||
            lower.contains("type=m3u") ||
            lower.contains("output=m3u")

        return when {
            value.isBlank() -> SmartSubscriptionDetection(
                null, 0f, "أدخل رابط الاشتراك أو بياناته أولاً.", true
            )
            isPlaylist && lower.substringBefore('?').endsWith(".m3u8") ->
                SmartSubscriptionDetection(SubscriptionType.M3U8, 0.99f, "تم التعرف على رابط M3U8.", false)
            isPlaylist ->
                SmartSubscriptionDetection(SubscriptionType.M3U, 0.99f, "تم التعرف على رابط Playlist M3U.", false)
            isStalkerPath || hasMac ->
                SmartSubscriptionDetection(SubscriptionType.STALKER, 0.95f, "تم التعرف على بوابة Stalker أو وجود عنوان MAC.", false)
            username.isNotBlank() && password.isNotBlank() ->
                SmartSubscriptionDetection(SubscriptionType.XTREAM, 0.90f, "بيانات اسم المستخدم وكلمة المرور تشير إلى Xtream Codes.", false)
            else -> SmartSubscriptionDetection(
                null, 0.35f,
                "الرابط وحده لا يكفي للتمييز بين Xtream وStalker. اختر النوع لتجنب رفض اشتراك صحيح.",
                true
            )
        }
    }

    suspend fun saveSubscription(
        name: String,
        input: String,
        username: String = "",
        password: String = "",
        macAddress: String = "",
        selectedType: SubscriptionType? = null,
        extraParams: String = "",
        setDefault: Boolean = true,
        verifyBeforeSave: Boolean = true
    ): Long {
        val detection = detectSubscription(input, username, password, macAddress)
        val type = selectedType ?: detection.type
            ?: throw IllegalArgumentException(detection.reason)

        return repository.saveSubscription(
            name = name,
            type = type,
            serverUrl = input.trim(),
            username = username.trim(),
            password = password,
            macAddress = macAddress.trim(),
            extraParams = extraParams,
            setDefault = setDefault,
            verifyBeforeSave = verifyBeforeSave
        )
    }

    /** Small diagnostic only; it does not replace or clear the saved catalog. */
    suspend fun diagnose(subscriptionId: Long): Result<String> =
        repository.verifySample(subscriptionId)

    /** Full catalog import/sync. The repository owns protocol-specific paging and persistence. */
    suspend fun synchronize(subscriptionId: Long): Result<String> =
        repository.syncFull(subscriptionId)
}
