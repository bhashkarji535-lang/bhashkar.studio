package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.AppCheckState
import com.example.AppCheckStatus
import com.example.model.AstraMode
import com.example.model.ChatMessage
import com.example.model.MessageRole
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "AstraGeminiService"

const val MODEL_HYDROGEN = "gemini-4-hydrogen"
const val MODEL_FLASH_LITE = "gemini-3.5-flash-lite"

private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_HISTORY_TURNS = 8
private const val MAX_IMAGE_DIMENSION_PX = 1600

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

enum class GeminiErrorType {
    APP_CHECK_FAILURE,
    TIMEOUT,
    QUOTA_EXCEEDED,
    SERVER_UNAVAILABLE,
    INVALID_REQUEST,
    NETWORK_OR_UNKNOWN
}

data class GeminiErrorInfo(
    val type: GeminiErrorType,
    val userMessage: String
)

sealed interface GeminiStreamEvent {
    data class Loading(val modelName: String) : GeminiStreamEvent
    data class Chunk(
        val delta: String,
        val accumulated: String,
        val modelName: String
    ) : GeminiStreamEvent
    data class Success(
        val fullText: String,
        val modelName: String
    ) : GeminiStreamEvent
    data class Error(
        val error: GeminiErrorInfo
    ) : GeminiStreamEvent
}

private data class ModelPair(
    val primaryName: String,
    val primary: GenerativeModel,
    val fallbackName: String?,
    val fallback: GenerativeModel?
)

/**
 * Secure gateway between Astra AI and the Gemini API via Firebase AI Logic.
 *
 * Authentication is handled exclusively by Firebase App Check attestation
 * (debug token in debug builds, reCAPTCHA Enterprise in release builds) — no
 * client-side GEMINI_API_KEY is stored or packaged in the APK.
 */
class AstraGeminiService {

    // Lazily populated per-mode model pairs so Firebase.ai is only evaluated
    // after configureAppCheck(this, intent) has run and on first inference.
    private val modelCache = mutableMapOf<AstraMode, ModelPair>()

    private fun getModelPair(mode: AstraMode): ModelPair = modelCache.getOrPut(mode) {
        val sharedInstruction = content { text(mode.systemInstruction) }
        val primaryName = mode.preferredModel

        if (primaryName == MODEL_FLASH_LITE) {
            ModelPair(
                primaryName = MODEL_FLASH_LITE,
                primary = createModel(MODEL_FLASH_LITE, ThinkingLevel.MINIMAL, sharedInstruction),
                fallbackName = null,
                fallback = null
            )
        } else {
            // Pair gemini-4-hydrogen (LOW) with gemini-3.5-flash-lite (MINIMAL)
            // and mirror systemInstruction on both models.
            ModelPair(
                primaryName = primaryName,
                primary = createModel(primaryName, ThinkingLevel.LOW, sharedInstruction),
                fallbackName = MODEL_FLASH_LITE,
                fallback = createModel(MODEL_FLASH_LITE, ThinkingLevel.MINIMAL, sharedInstruction)
            )
        }
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = systemInstruction,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    /**
     * Streams a response from Gemini AI with App Check authentication checks,
     * split-timeout transient failover, and safe multimodal preprocessing.
     */
    fun streamResponse(
        mode: AstraMode,
        prompt: String,
        imageBitmap: Bitmap?,
        previousHistory: List<ChatMessage>
    ): Flow<GeminiStreamEvent> = flow {
        // Surface App Check initialization failure immediately instead of sending
        // unattested requests that fail later with HTTP 403.
        val appCheckState = AppCheckStatus.state.value
        if (appCheckState is AppCheckState.Failed) {
            emit(
                GeminiStreamEvent.Error(
                    GeminiErrorInfo(
                        type = GeminiErrorType.APP_CHECK_FAILURE,
                        userMessage = "Request authentication unavailable: ${appCheckState.reason}"
                    )
                )
            )
            return@flow
        }

        val pair = try {
            getModelPair(mode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize Gemini model", e)
            emit(GeminiStreamEvent.Error(classifyError(e)))
            return@flow
        }

        val preparedImage = imageBitmap?.let { prepareImageForUpload(it) }
        val historyTurns = if (preparedImage == null) {
            buildAlternatingHistory(previousHistory)
        } else {
            emptyList()
        }

        val accumulated = StringBuilder()
        var activeModelName = pair.primaryName

        suspend fun streamWithModel(
            model: GenerativeModel,
            modelName: String,
            timeoutMs: Long
        ): String {
            activeModelName = modelName
            accumulated.clear()
            emit(GeminiStreamEvent.Loading(modelName))

            withTimeout(timeoutMs) {
                val responseFlow = if (preparedImage != null) {
                    val multimodalContent = content {
                        image(preparedImage)
                        text(
                            if (prompt.isNotBlank()) prompt
                            else "Please analyze and describe this image in detail."
                        )
                    }
                    model.generateContentStream(multimodalContent)
                } else if (historyTurns.isNotEmpty()) {
                    val chat = model.startChat(history = historyTurns)
                    chat.sendMessageStream(prompt)
                } else {
                    model.generateContentStream(prompt)
                }

                responseFlow.collect { chunk ->
                    // Thought-only chunks emit null/empty text; only forward visible tokens.
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(
                            GeminiStreamEvent.Chunk(
                                delta = delta,
                                accumulated = accumulated.toString(),
                                modelName = modelName
                            )
                        )
                    }
                }
            }

            return accumulated.toString()
        }

        try {
            val resultText = try {
                streamWithModel(pair.primary, pair.primaryName, PRIMARY_TIMEOUT_MS)
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                val fallback = pair.fallback
                val fallbackName = pair.fallbackName
                if (fallback != null && fallbackName != null && accumulated.isEmpty()) {
                    Log.w(TAG, "Primary model ${pair.primaryName} timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to $fallbackName", e)
                    streamWithModel(fallback, fallbackName, FALLBACK_TIMEOUT_MS)
                } else {
                    throw e
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val fallback = pair.fallback
                val fallbackName = pair.fallbackName
                if (fallback != null && fallbackName != null && accumulated.isEmpty() && isTransientAiFailure(e)) {
                    Log.w(TAG, "Primary model ${pair.primaryName} hit transient error; failing over to $fallbackName", e)
                    streamWithModel(fallback, fallbackName, FALLBACK_TIMEOUT_MS)
                } else {
                    throw e
                }
            }

            if (resultText.isNotBlank()) {
                emit(GeminiStreamEvent.Success(fullText = resultText, modelName = activeModelName))
            } else {
                emit(
                    GeminiStreamEvent.Error(
                        GeminiErrorInfo(
                            type = GeminiErrorType.NETWORK_OR_UNKNOWN,
                            userMessage = "Astra AI returned an empty response. Please retry."
                        )
                    )
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini streaming timed out", e)
            emit(
                GeminiStreamEvent.Error(
                    GeminiErrorInfo(
                        type = GeminiErrorType.TIMEOUT,
                        userMessage = "Request timed out. Please check your connection and retry."
                    )
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini streaming failed", e)
            emit(GeminiStreamEvent.Error(classifyError(e)))
        }
    }

    companion object {
        /**
         * Returns true only for transient availability errors where failing over
         * to gemini-3.5-flash-lite is safe. Never fails over on HTTP 400/401/403
         * or App Check attestation failures.
         */
        fun isTransientAiFailure(e: Exception): Boolean {
            if (e is RequestTimeoutException || e is QuotaExceededException) {
                return true
            }
            if (e is ServerException) {
                val message = e.message.orEmpty().lowercase()
                if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                    return false
                }
                return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                    TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
            }
            return false
        }

        fun classifyError(e: Exception): GeminiErrorInfo {
            val rawMessage = e.localizedMessage ?: e.message.orEmpty()
            val normalized = rawMessage.lowercase()

            return when {
                "app check" in normalized || Regex("\\b403\\b").containsMatchIn(normalized) ->
                    GeminiErrorInfo(
                        type = GeminiErrorType.APP_CHECK_FAILURE,
                        userMessage = "Authentication failed (App Check). Please verify the app is properly launched and try again."
                    )
                e is QuotaExceededException || Regex("\\b429\\b").containsMatchIn(normalized) || "quota" in normalized ->
                    GeminiErrorInfo(
                        type = GeminiErrorType.QUOTA_EXCEEDED,
                        userMessage = "Rate limit reached. Please wait a moment and retry."
                    )
                e is RequestTimeoutException || "deadline exceeded" in normalized ->
                    GeminiErrorInfo(
                        type = GeminiErrorType.TIMEOUT,
                        userMessage = "Request timed out. Please check your connection and retry."
                    )
                Regex("\\b400\\b").containsMatchIn(normalized) ->
                    GeminiErrorInfo(
                        type = GeminiErrorType.INVALID_REQUEST,
                        userMessage = rawMessage.ifBlank { "Invalid request sent to Gemini AI." }
                    )
                Regex("\\b(?:503|504)\\b").containsMatchIn(normalized) || "unavailable" in normalized || "overloaded" in normalized ->
                    GeminiErrorInfo(
                        type = GeminiErrorType.SERVER_UNAVAILABLE,
                        userMessage = "Gemini AI is temporarily busy. Please try again shortly."
                    )
                else ->
                    GeminiErrorInfo(
                        type = GeminiErrorType.NETWORK_OR_UNKNOWN,
                        userMessage = rawMessage.ifBlank { "Failed to connect to Gemini AI." }
                    )
            }
        }

        /**
         * Builds a strictly alternating user/model history list ending with a
         * model turn so the upcoming user prompt always conforms to Gemini's
         * multi-turn chat contract.
         */
        fun buildAlternatingHistory(messages: List<ChatMessage>): List<Content> {
            val turns = mutableListOf<Content>()
            var expectedRole = MessageRole.USER

            for (msg in messages.takeLast(MAX_HISTORY_TURNS)) {
                if (msg.role == expectedRole && msg.content.isNotBlank()) {
                    val roleTag = if (msg.role == MessageRole.USER) "user" else "model"
                    turns.add(
                        content(roleTag) {
                            msg.imageBitmap?.let { image(prepareImageForUpload(it)) }
                            text(msg.content)
                        }
                    )
                    expectedRole = if (expectedRole == MessageRole.USER) {
                        MessageRole.MODEL
                    } else {
                        MessageRole.USER
                    }
                }
            }

            if (expectedRole == MessageRole.MODEL && turns.isNotEmpty()) {
                turns.removeAt(turns.size - 1)
            }

            return turns
        }

        /**
         * Downscales oversized bitmaps proportionally so inline image payloads
         * remain comfortably below Firebase AI Logic's 20MB limit (avoiding HTTP 413).
         */
        fun prepareImageForUpload(bitmap: Bitmap): Bitmap {
            val maxDim = max(bitmap.width, bitmap.height)
            if (maxDim <= MAX_IMAGE_DIMENSION_PX) return bitmap

            val scale = MAX_IMAGE_DIMENSION_PX.toFloat() / maxDim.toFloat()
            val targetWidth = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
            val targetHeight = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
            return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
        }
    }
}
