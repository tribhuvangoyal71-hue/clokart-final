package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.model.ClokartCatalog
import com.example.model.FOUNDER_NAME
import com.example.model.Product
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.UUID

private const val AI_TAG = "TrivokartAI"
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

data class AiChatBubble(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val matchedProductIds: List<String> = emptyList()
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val partialText: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

class AiShoppingViewModel : ViewModel() {

    private val sharedSystemInstruction = content {
        text(
            """
            You are Trivokart AI Shopping Assistant for Trivokart (founded by $FOUNDER_NAME).
            - Reply in friendly, clear Hinglish or English matching the user's language.
            - Recommend ONLY products from the LIVE TRIVOKART CATALOG provided in each prompt. Never invent products or prices not in the catalog.
            - Always mention the exact product name (verbatim so the app can link it), selling price in ₹, stock status, and available sizes/colors when helpful.
            - Mention relevant Trivokart coupons when helpful: TRIVO10 (10% off up to ₹300 on ₹499+), WELCOME100 (Flat ₹100 off on ₹799+), FREESHIP (Free delivery on ₹299+), and automatic Free Delivery on ₹999+.
            - Also remind users they can pay via Real UPI (GPay/PhonePe/Paytm) or COD, and request Return/Replacement after delivery.
            - Keep responses concise, structured with short bullets, and warm.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = sharedSystemInstruction
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val chatHistory = mutableListOf<Content>()

    private val _messages = MutableStateFlow<List<AiChatBubble>>(
        listOf(
            AiChatBubble(
                isUser = false,
                text = "Namaste! Main hoon Trivokart AI Shopping Assistant. Aapko budget, gift, fashion, electronics ya ghar ke liye kya chahiye? Bolkar ya likhkar poochiye!"
            )
        )
    )
    val messages: StateFlow<List<AiChatBubble>> = _messages.asStateFlow()

    private val _uiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val uiState: StateFlow<AiUiState> = _uiState.asStateFlow()

    private fun isTransientAiFailure(e: Exception): Boolean {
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

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(AI_TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun sendMessage(rawQuery: String, liveProducts: List<Product>) {
        val query = rawQuery.trim()
        if (query.isBlank() || _uiState.value is AiUiState.Loading || _uiState.value is AiUiState.Streaming) {
            return
        }

        _messages.value = _messages.value + AiChatBubble(isUser = true, text = query)
        _uiState.value = AiUiState.Loading

        val catalogSummary = buildCatalogSnapshot(liveProducts)
        val promptWithCatalog = """
            LIVE TRIVOKART CATALOG (${liveProducts.size} active items):
            $catalogSummary

            CUSTOMER QUESTION:
            $query
        """.trimIndent()

        viewModelScope.launch {
            try {
                val replyText = runWithFallback { model ->
                    val chat = model.startChat(history = chatHistory.toList())
                    val buffer = StringBuilder()
                    chat.sendMessageStream(promptWithCatalog).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            _uiState.value = AiUiState.Streaming(buffer.toString())
                        }
                    }
                    buffer.toString()
                }

                if (replyText.isNotBlank()) {
                    chatHistory.add(content("user") { text(query) })
                    chatHistory.add(content("model") { text(replyText) })
                    if (chatHistory.size > 16) {
                        chatHistory.removeAt(0)
                        chatHistory.removeAt(0)
                    }
                    val matchedIds = matchProductsInText(replyText, liveProducts)
                    _messages.value = _messages.value + AiChatBubble(
                        isUser = false,
                        text = replyText.trim(),
                        matchedProductIds = matchedIds
                    )
                    _uiState.value = AiUiState.Idle
                    if (BuildConfig.DEBUG) {
                        Log.d(AI_TAG, "AI chat reply (${replyText.length} chars, ${matchedIds.size} matches)")
                    }
                } else {
                    _uiState.value = AiUiState.Error("AI returned an empty response. Please try again.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(AI_TAG, "AI request timed out after fallback", e)
                _uiState.value = AiUiState.Error("AI response timed out. Please check your internet and retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_TAG, "Firebase AI inference failed", e)
                _uiState.value = AiUiState.Error(
                    e.localizedMessage ?: "AI Assistant request failed. Please try again."
                )
            }
        }
    }

    fun clearChat() {
        chatHistory.clear()
        _uiState.value = AiUiState.Idle
        _messages.value = listOf(
            AiChatBubble(
                isUser = false,
                text = "Nayi chat shuru ho gayi hai! Bataiye Trivokart par aap kya dhoondh rahe hain?"
            )
        )
    }

    private fun buildCatalogSnapshot(products: List<Product>): String {
        if (products.isEmpty()) return "Catalog is currently empty."
        return products.take(40).joinToString("\n") { p ->
            val catTitle = ClokartCatalog.categoryById(p.categoryId).shortTitle
            val stockLabel = if (p.stockCount > 0) "${p.stockCount} in stock" else "OUT OF STOCK"
            "- ${p.name} | Category: $catTitle/${p.subCategory} | Price: ₹${p.priceInr.toInt()} (MRP ₹${p.originalPriceInr.toInt()}) | Stock: $stockLabel | Sizes: ${p.sizes.take(5).joinToString(",")} | Colors: ${p.colors.take(4).joinToString(",")}"
        }
    }

    private fun matchProductsInText(reply: String, products: List<Product>): List<String> {
        val lower = reply.lowercase()
        return products
            .filter { p ->
                val full = p.name.trim().lowercase()
                full.length >= 4 && lower.contains(full)
            }
            .take(5)
            .map { it.id }
    }
}
