package com.example.ai

import android.util.Log
import com.example.data.iptv.SubscriptionDoctorReport
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "RokhouAiEngine"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false
)

data class AiRecommendationItem(
    val title: String,
    val mediaType: String,
    val category: String,
    val matchScore: Int,
    val reason: String
)

data class AiDoctorDiagnosis(
    val headline: String,
    val severity: String,
    val rootCause: String,
    val recommendedAction: String,
    val steps: List<String>
)

data class SmartSearchIntent(
    val keywords: List<String>,
    val mediaType: String,
    val summary: String
)

data class PlaybackTroubleshootingAdvice(
    val headline: String,
    val rootCause: String,
    val preferBackupSource: Boolean,
    val recommendedStep: String,
    val tips: List<String>
)

data class AiMediaTranslation(
    val translatedTitle: String,
    val translatedText: String,
    val moodTag: String,
    val whyWatch: String,
    val targetLang: String
)

sealed interface AiLoadState<out T> {
    data object Idle : AiLoadState<Nothing>
    data object Loading : AiLoadState<Nothing>
    data class Success<T>(val data: T) : AiLoadState<T>
    data class Error(val message: String) : AiLoadState<Nothing>
}

/**
 * Production Gemini AI engine backed by Firebase AI Logic (no client-side API key).
 * Uses gemini-4-hydrogen (LOW thinking) with split-timeout failover to gemini-3.5-flash-lite (MINIMAL).
 */
class RokhouAiEngine {

    private val conciergeInstruction = content {
        text(
            "You are ROKHOU AI, the intelligent assistant built inside ROKHOU WORLD LAUNCHER smart TV & IPTV launcher. " +
                "Reply concisely, warmly, and clearly in the user's language (Arabic/Darija, French, or English). " +
                "Help users pick movies, series, live channels, sports events, and troubleshoot IPTV subscriptions (Xtream Codes, M3U/M3U8, Stalker MAC). " +
                "Never invent passwords or ask for private credentials. Keep answers practical and easy to read on phones and TVs."
        )
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = conciergeInstruction
        )

    private val primaryChatModel by lazy { createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackChatModel by lazy { createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private val recommendationsSchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Exact title of the movie, series, or live channel"),
                        "mediaType" to Schema.enumeration(listOf("MOVIE", "SERIES", "LIVE"), description = "Content type"),
                        "category" to Schema.string(description = "Short genre or category label"),
                        "matchScore" to Schema.integer(description = "Match percentage from 75 to 99"),
                        "reason" to Schema.string(description = "Short one-sentence reason in the requested language")
                    )
                ),
                description = "Exactly 6 curated recommendations"
            )
        )
    )

    private fun createRecsModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = recommendationsSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryRecsModel by lazy { createRecsModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackRecsModel by lazy { createRecsModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private val doctorSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "Short clear diagnosis headline"),
            "severity" to Schema.enumeration(listOf("OK", "WARNING", "CRITICAL"), description = "Severity status"),
            "rootCause" to Schema.string(description = "Plain-language explanation of the root cause"),
            "recommendedAction" to Schema.string(description = "Single best action to fix or optimize"),
            "steps" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 concise actionable troubleshooting steps"
            )
        )
    )

    private fun createDoctorModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = doctorSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryDoctorModel by lazy { createDoctorModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackDoctorModel by lazy { createDoctorModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private val searchIntentSchema = Schema.obj(
        properties = mapOf(
            "keywords" to Schema.array(
                items = Schema.string(),
                description = "2 to 6 concise search terms (original language + English/Arabic equivalents common in IPTV lists)"
            ),
            "mediaType" to Schema.enumeration(listOf("ALL", "LIVE", "VOD", "SERIES", "EPG"), description = "Best matching media section"),
            "summary" to Schema.string(description = "One short friendly phrase explaining what the user wants")
        )
    )

    private fun createSearchIntentModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = searchIntentSchema
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primarySearchIntentModel by lazy { createSearchIntentModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackSearchIntentModel by lazy { createSearchIntentModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private val playbackHelpSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "Short friendly headline"),
            "rootCause" to Schema.string(description = "Plain-language probable cause"),
            "preferBackupSource" to Schema.boolean(description = "True if switching to an alternative source is recommended"),
            "recommendedStep" to Schema.string(description = "Single best action to try immediately"),
            "tips" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 concise troubleshooting tips"
            )
        )
    )

    private fun createPlaybackHelpModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = playbackHelpSchema
                maxOutputTokens = 1536
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryPlaybackHelpModel by lazy { createPlaybackHelpModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackPlaybackHelpModel by lazy { createPlaybackHelpModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private val translationSchema = Schema.obj(
        properties = mapOf(
            "translatedTitle" to Schema.string(description = "Natural translated title in target language"),
            "translatedText" to Schema.string(description = "Clear natural translation of the synopsis, EPG description, or subtitle line"),
            "moodTag" to Schema.string(description = "Short 2-word mood/genre tag in target language"),
            "whyWatch" to Schema.string(description = "One concise engaging sentence explaining what to expect or why it fits")
        )
    )

    private fun createTranslationModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = translationSchema
                maxOutputTokens = 1536
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryTranslationModel by lazy { createTranslationModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackTranslationModel by lazy { createTranslationModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamChatReply(
        history: List<AiChatMessage>,
        userMessage: String,
        libraryContext: String,
        onPartial: (String) -> Unit
    ): String {
        val chatHistory = mutableListOf<Content>()
        if (libraryContext.isNotBlank()) {
            chatHistory.add(content("user") { text("Current user library summary (for grounded suggestions):\n$libraryContext") })
            chatHistory.add(content("model") { text("Understood. I will prioritize recommending items from the user's library when relevant.") })
        }
        history.takeLast(10).forEach { msg ->
            if (msg.text.isNotBlank()) {
                chatHistory.add(content(if (msg.isUser) "user" else "model") { text(msg.text) })
            }
        }
        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartial(buffer.toString())
                }
            }
            buffer.toString().also {
                if (it.isBlank()) throw IllegalStateException("Empty AI response received.")
            }
        }
    }

    suspend fun curateRecommendations(
        moodLabel: String,
        languageCode: String,
        sampleTitles: List<String>
    ): List<AiRecommendationItem> {
        val catalogHint = if (sampleTitles.isNotEmpty()) {
            "Prefer selecting matching titles from the user's real catalog when possible:\n" +
                sampleTitles.take(45).joinToString(" | ")
        } else {
            "The user's library is currently empty, so suggest 6 globally acclaimed titles matching the mood."
        }
        val prompt = """
            Language for category and reason: $languageCode.
            User mood / request: $moodLabel.
            $catalogHint
            Return exactly 6 diverse, exciting recommendations.
        """.trimIndent()

        val jsonText = runWithFallback(primaryRecsModel, fallbackRecsModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonText.isBlank()) throw IllegalStateException("AI returned an empty recommendation payload.")
        val root = JSONObject(jsonText)
        val arr = root.getJSONArray("items")
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    AiRecommendationItem(
                        title = obj.getString("title"),
                        mediaType = obj.optString("mediaType", "MOVIE"),
                        category = obj.optString("category", ""),
                        matchScore = obj.optInt("matchScore", 90).coerceIn(75, 99),
                        reason = obj.optString("reason", "")
                    )
                )
            }
        }
    }

    suspend fun analyzeSubscriptionReport(
        report: SubscriptionDoctorReport,
        languageCode: String
    ): AiDoctorDiagnosis {
        val prompt = """
            You are an expert IPTV diagnostics engineer specializing in Xtream Codes, M3U/M3U8, and Stalker Portal MAC protocols.
            Language for response: $languageCode.
            Analyze this redacted technical diagnostic report (no passwords included) and explain the real cause and concrete fix:
            ${report.redactedSummary}
        """.trimIndent()

        val jsonText = runWithFallback(primaryDoctorModel, fallbackDoctorModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonText.isBlank()) throw IllegalStateException("AI returned an empty diagnosis.")
        val root = JSONObject(jsonText)
        val stepsArr = root.getJSONArray("steps")
        val steps = (0 until stepsArr.length()).map { stepsArr.getString(it) }
        return AiDoctorDiagnosis(
            headline = root.getString("headline"),
            severity = root.optString("severity", "WARNING"),
            rootCause = root.getString("rootCause"),
            recommendedAction = root.getString("recommendedAction"),
            steps = steps
        )
    }

    suspend fun streamContextualReply(
        sectionLabel: String,
        profileSummary: String,
        libraryContext: String,
        history: List<AiChatMessage>,
        userMessage: String,
        onPartial: (String) -> Unit
    ): String {
        val enrichedContext = buildString {
            append("Active app section: $sectionLabel.\n")
            if (profileSummary.isNotBlank()) append("Learned user profile: $profileSummary\n")
            if (libraryContext.isNotBlank()) append("Library snapshot: $libraryContext")
        }
        return streamChatReply(
            history = history,
            userMessage = userMessage,
            libraryContext = enrichedContext,
            onPartial = onPartial
        )
    }

    suspend fun parseSmartSearchIntent(
        query: String,
        sampleCategories: List<String>,
        languageCode: String
    ): SmartSearchIntent {
        val catHint = if (sampleCategories.isNotEmpty()) {
            "Available catalog categories: ${sampleCategories.take(30).joinToString(", ")}"
        } else {
            "No categories loaded yet."
        }
        val prompt = """
            You are an intelligent IPTV search query interpreter.
            User language: $languageCode.
            User natural-language query: "$query".
            $catHint
            Expand into concise IPTV-friendly keywords (including short Arabic/English/French variants used in channel & movie titles like sport, news, kids, action, doc, quran).
        """.trimIndent()

        val jsonText = runWithFallback(primarySearchIntentModel, fallbackSearchIntentModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonText.isBlank()) throw IllegalStateException("Empty search intent response.")
        val root = JSONObject(jsonText)
        val kwArr = root.getJSONArray("keywords")
        val keywords = (0 until kwArr.length())
            .map { kwArr.getString(it).trim() }
            .filter { it.isNotBlank() }
        return SmartSearchIntent(
            keywords = keywords.ifEmpty { listOf(query.trim()) },
            mediaType = root.optString("mediaType", "ALL").uppercase(),
            summary = root.optString("summary", query.trim())
        )
    }

    suspend fun diagnosePlaybackFailure(
        title: String,
        mediaType: String,
        errorDetail: String,
        hasBackupSource: Boolean,
        languageCode: String
    ): PlaybackTroubleshootingAdvice {
        val prompt = """
            You are an expert Media3 / ExoPlayer & IPTV stream engineer.
            Language for response: $languageCode.
            Stream title: "$title" ($mediaType).
            Observed playback error: "$errorDetail".
            Alternative backup channel available in app: $hasBackupSource.
            Diagnose concisely and suggest practical fixes (e.g., backup source, player timeout, reconnect, decoder, network stability).
        """.trimIndent()

        val jsonText = runWithFallback(primaryPlaybackHelpModel, fallbackPlaybackHelpModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonText.isBlank()) throw IllegalStateException("Empty playback help response.")
        val root = JSONObject(jsonText)
        val tipsArr = root.getJSONArray("tips")
        val tips = (0 until tipsArr.length()).map { tipsArr.getString(it) }
        return PlaybackTroubleshootingAdvice(
            headline = root.getString("headline"),
            rootCause = root.getString("rootCause"),
            preferBackupSource = root.optBoolean("preferBackupSource", hasBackupSource),
            recommendedStep = root.getString("recommendedStep"),
            tips = tips
        )
    }

    suspend fun translateAndBriefMedia(
        title: String,
        originalText: String,
        mediaType: String,
        category: String,
        targetLang: String
    ): AiMediaTranslation {
        val langName = when (targetLang.lowercase()) {
            "ar" -> "Arabic (clear modern Arabic)"
            "fr" -> "French"
            "en" -> "English"
            else -> targetLang
        }
        val prompt = """
            You are an expert entertainment translator and smart TV guide editor.
            Translate and enrich the following $mediaType metadata into $langName.
            Title: "$title"
            Category/Genre: "$category"
            Original text / EPG / synopsis: "${originalText.ifBlank { "(none provided — create a helpful brief based only on title and category, without inventing plot spoilers)" }}"
            Return natural, crisp, easy-to-read phrasing suitable for phone and smart TV screens.
        """.trimIndent()

        val jsonText = runWithFallback(primaryTranslationModel, fallbackTranslationModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonText.isBlank()) throw IllegalStateException("Empty AI translation response.")
        val root = JSONObject(jsonText)
        return AiMediaTranslation(
            translatedTitle = root.optString("translatedTitle", title).ifBlank { title },
            translatedText = root.optString("translatedText", originalText),
            moodTag = root.optString("moodTag", category),
            whyWatch = root.optString("whyWatch", ""),
            targetLang = targetLang
        )
    }

    suspend fun translateQuickLine(
        text: String,
        targetLang: String
    ): String {
        val langName = when (targetLang.lowercase()) {
            "ar" -> "Arabic"
            "fr" -> "French"
            "en" -> "English"
            else -> targetLang
        }
        val prompt = "Translate this TV/movie subtitle or program line naturally and concisely into $langName. Return ONLY the translated text without quotes:\n$text"
        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString().trim().also {
                if (it.isBlank()) throw IllegalStateException("Empty translation.")
            }
        }
    }

    companion object {
        fun readableError(e: Exception): String = when (e) {
            is TimeoutCancellationException -> "انتهت مهلة الذكاء الاصطناعي. يرجى المحاولة مرة أخرى."
            else -> e.localizedMessage?.takeIf { it.isNotBlank() } ?: "تعذّر الاتصال بخدمة الذكاء الاصطناعي."
        }
    }
}
