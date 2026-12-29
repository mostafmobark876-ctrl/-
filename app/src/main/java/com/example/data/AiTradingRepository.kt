package com.example.data

import android.util.Log
import com.example.domain.model.AiSignal
import com.example.domain.model.MarketAsset
import com.example.domain.model.SignalAction
import com.example.domain.model.UserProfile
import com.example.domain.model.VolatilityLevel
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

private const val TAG = "AiTradingRepository"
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

private const val COACH_SYSTEM_INSTRUCTION =
    "أنت محلل تداول ومستشار إدارة مخاطر محترف باللغة العربية داخل تطبيق تداول تجريبي تعليمي. " +
        "قدّم إجابات دقيقة ومختصرة ومنظمة تركز على إدارة المخاطر، وقف الخسارة (SL)، جني الأرباح (TP)، " +
        "وتقلب السوق (ATR). ذكّر المستخدم بلطف عند الحاجة أن التداول داخل التطبيق تجريبي وتعليمي وليس نصيحة مالية."

class AiTradingRepository {

    private val signalSchema = Schema.obj(
        properties = mapOf(
            "action" to Schema.enumeration(
                values = listOf("BUY", "SELL", "HOLD"),
                description = "Recommended simulated trading action",
            ),
            "confidence" to Schema.integer(description = "Confidence score from 0 to 100"),
            "summary" to Schema.string(description = "Concise technical and momentum analysis in Arabic (max 3 sentences)"),
            "suggestedEntry" to Schema.double(description = "Suggested entry price in USD"),
            "suggestedStopLoss" to Schema.double(description = "Volatility-adjusted Stop-Loss price in USD"),
            "suggestedTakeProfit" to Schema.double(description = "Risk-reward aligned Take-Profit price in USD"),
            "volatilityLevel" to Schema.enumeration(
                values = listOf("LOW", "MEDIUM", "HIGH", "EXTREME"),
                description = "Current volatility level",
            ),
            "riskNote" to Schema.string(description = "Concise Arabic risk management advice based on user risk settings"),
        )
    )

    private fun signalConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = signalSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun chatConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primarySignalModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = signalConfig(ThinkingLevel.LOW),
            systemInstruction = content { text(COACH_SYSTEM_INSTRUCTION) },
        )
    }

    private val fallbackSignalModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = signalConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content { text(COACH_SYSTEM_INSTRUCTION) },
        )
    }

    private val primaryChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = chatConfig(ThinkingLevel.LOW),
            systemInstruction = content { text(COACH_SYSTEM_INSTRUCTION) },
        )
    }

    private val fallbackChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = chatConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content { text(COACH_SYSTEM_INSTRUCTION) },
        )
    }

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
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateStructuredSignal(
        asset: MarketAsset,
        profile: UserProfile,
        atrValue: Double,
        autoSlLong: Double,
        autoTpLong: Double,
        autoSlShort: Double,
        autoTpShort: Double,
    ): AiSignal {
        val prompt = buildString {
            appendLine("حلّل الأصل التالي وقدّم إشارة تداول تجريبية مبنية على إدارة المخاطر والتقلبات:")
            appendLine("- الأصل: ${asset.nameAr} (${asset.symbol})")
            appendLine("- السعر الحالي: ${asset.currentPrice} USD")
            appendLine("- التغير خلال 24 ساعة: ${String.format("%.2f", asset.priceChangePct24h)}%")
            appendLine("- أعلى سعر 24س: ${asset.high24h} USD | أدنى سعر 24س: ${asset.low24h} USD")
            appendLine("- مؤشر التقلب (ATR): ${String.format("%.4f", atrValue)} USD (${String.format("%.2f", asset.volatilityPct)}%)")
            appendLine("- مستوى المخاطرة المفضل للمستخدم: ${profile.parsedRiskProfile.labelAr}")
            appendLine("- أقصى مخاطرة للصفقة: ${profile.maxRiskPerTradePct}% | العائد المستهدف: 1:${profile.defaultRiskRewardRatio}")
            appendLine("- مرجع شراء تلقائي: SL=${autoSlLong} / TP=${autoTpLong}")
            appendLine("- مرجع بيع تلقائي: SL=${autoSlShort} / TP=${autoTpShort}")
            appendLine("اختر BUY أو SELL أو HOLD مع احترام قيم SL/TP المناسبة لتقلب السوق، واكتب التحليل ونصيحة المخاطر بالعربية الواضحة.")
        }

        val rawJson = runWithFallback(primarySignalModel, fallbackSignalModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("لم يُرجِع نموذج الذكاء الاصطناعي استجابة صالحة.")
        }

        val json = JSONObject(rawJson)
        val action = SignalAction.fromString(json.optString("action", "HOLD"))
        val confidence = json.optInt("confidence", 60).coerceIn(0, 100).toLong()
        val summary = json.optString("summary").ifBlank { "تحليل فني غير متاح حالياً." }.take(1200)
        val entry = json.optDouble("suggestedEntry", asset.currentPrice)
            .takeIf { it > 0.0 && !it.isNaN() } ?: asset.currentPrice
        val fallbackSl = if (action == SignalAction.SELL) autoSlShort else autoSlLong
        val fallbackTp = if (action == SignalAction.SELL) autoTpShort else autoTpLong
        val sl = json.optDouble("suggestedStopLoss", fallbackSl)
            .takeIf { it > 0.0 && !it.isNaN() } ?: fallbackSl
        val tp = json.optDouble("suggestedTakeProfit", fallbackTp)
            .takeIf { it > 0.0 && !it.isNaN() } ?: fallbackTp
        val vol = VolatilityLevel.fromString(json.optString("volatilityLevel", asset.volatilityLevel.name))
        val riskNote = json.optString("riskNote")
            .ifBlank { "التزم بنسبة مخاطرة لا تتجاوز ${profile.maxRiskPerTradePct}% من المحفظة." }
            .take(600)

        return AiSignal(
            assetId = asset.id,
            symbol = asset.symbol,
            action = action.name,
            confidence = confidence,
            summary = summary,
            suggestedEntry = entry,
            suggestedStopLoss = sl,
            suggestedTakeProfit = tp,
            volatilityLevel = vol.name,
            riskNote = riskNote,
        )
    }

    suspend fun sendChatTurnStream(
        history: List<Content>,
        userMessage: String,
        contextSnapshot: String,
        onPartialText: (String) -> Unit,
    ): String {
        val enrichedPrompt = buildString {
            appendLine("[سياق المحفظة والسوق الحالي]")
            appendLine(contextSnapshot)
            appendLine("[سؤال المستخدم]")
            append(userMessage)
        }

        val fullReply = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = history)
            val accumulated = StringBuilder()
            chat.sendMessageStream(enrichedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onPartialText(accumulated.toString())
                }
            }
            accumulated.toString()
        }

        if (fullReply.isBlank()) {
            throw IllegalStateException("لم تصل إجابة من المساعد الذكي. يرجى إعادة المحاولة.")
        }
        return fullReply
    }
}
