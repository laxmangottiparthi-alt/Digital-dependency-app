package com.example.ai

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.domain.BalanceAnalytics
import com.example.ui.viewmodel.DependencyUiState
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class AiActionPlan(
    val headline: String,
    val summary: String,
    val topPattern: String,
    val actionSteps: List<String>,
    val encouragement: String
)

sealed interface AiPlanUiState {
    data object Idle : AiPlanUiState
    data object Loading : AiPlanUiState
    data class Success(val plan: AiActionPlan) : AiPlanUiState
    data class Error(val message: String) : AiPlanUiState
}

data class AiChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false
)

sealed interface AiChatStatus {
    data object Idle : AiChatStatus
    data object WaitingForFirstToken : AiChatStatus
    data object Streaming : AiChatStatus
    data class Error(val message: String) : AiChatStatus
}

class WellnessAiViewModel : ViewModel() {

    private val systemPrompt = content {
        text(
            "You are a warm, practical digital-wellness coach inside the Digital Dependency Android app. " +
                "Your goal is to help the user build healthier, intentional smartphone habits using their real usage statistics. " +
                "Keep advice constructive, specific, concise, and encouraging — never judgmental or shaming. " +
                "CRITICAL: Never claim to diagnose addiction, mental health conditions, or medical issues."
        )
    }

    private val actionPlanSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "Short supportive headline, max 8 words"),
            "summary" to Schema.string(description = "2 concise sentences interpreting today's screen time"),
            "topPattern" to Schema.string(description = "Single most notable usage pattern observed"),
            "actionSteps" to Schema.array(
                items = Schema.string(description = "Concrete, practical step for today"),
                description = "3 short actionable steps tailored to the user's apps and schedule"
            ),
            "encouragement" to Schema.string(description = "1 warm encouraging closing sentence")
        )
    )

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun createPlanModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = actionPlanSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW keeps latency low.
        createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val primaryPlanModel by lazy {
        createPlanModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackPlanModel by lazy {
        createPlanModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val _planState = MutableStateFlow<AiPlanUiState>(AiPlanUiState.Idle)
    val planState: StateFlow<AiPlanUiState> = _planState.asStateFlow()

    private val _messages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    private val _chatStatus = MutableStateFlow<AiChatStatus>(AiChatStatus.Idle)
    val chatStatus: StateFlow<AiChatStatus> = _chatStatus.asStateFlow()

    private val conversationHistory = mutableListOf<Content>()
    private var nextMessageId = 1L

    private fun formatAiError(e: Exception, fallback: String): String {
        val raw = listOfNotNull(e.message, e.cause?.message).joinToString(" ")
        val lower = raw.lowercase()
        return when {
            "app check" in lower || "attestation" in lower || "debug token" in lower ->
                "Firebase App Check rejected this build. In Firebase Console → App Check, register this device's debug token (Debug builds) or verify reCAPTCHA Enterprise and your SHA-256 fingerprint (Release builds), then wait 2 minutes and retry."
            "too many attempts" in lower ->
                "Firebase App Check temporarily rate-limited requests after failed token checks. Fix the App Check token/SHA-256 setup in Firebase Console, wait a few minutes, and retry."
            else -> e.localizedMessage?.takeIf { it.isNotBlank() } ?: fallback
        }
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

    fun generateActionPlan(state: DependencyUiState) {
        if (_planState.value is AiPlanUiState.Loading) return
        _planState.value = AiPlanUiState.Loading

        val usageSummary = buildUsageContext(state)
        val prompt = """
            Analyze my current smartphone usage stats and create a personalized daily wellness action plan.
            $usageSummary
        """.trimIndent()

        viewModelScope.launch {
            try {
                val jsonString = runWithFallback(primaryPlanModel, fallbackPlanModel) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                        }
                    }
                    buffer.toString()
                }
                if (jsonString.isBlank()) {
                    _planState.value = AiPlanUiState.Error("The AI coach returned an empty plan. Please try again.")
                    return@launch
                }

                val json = JSONObject(jsonString)
                val stepsArr = json.getJSONArray("actionSteps")
                val steps = (0 until stepsArr.length()).map { stepsArr.getString(it) }
                val plan = AiActionPlan(
                    headline = json.getString("headline"),
                    summary = json.getString("summary"),
                    topPattern = json.getString("topPattern"),
                    actionSteps = steps,
                    encouragement = json.getString("encouragement")
                )
                _planState.value = AiPlanUiState.Success(plan)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Action plan generation timed out", e)
                _planState.value = AiPlanUiState.Error("Request timed out. Check your connection and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate AI action plan", e)
                _planState.value = AiPlanUiState.Error(
                    formatAiError(e, "Unable to generate your AI plan right now.")
                )
            }
        }
    }

    fun sendMessage(userText: String, state: DependencyUiState) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty() || _chatStatus.value is AiChatStatus.WaitingForFirstToken || _chatStatus.value is AiChatStatus.Streaming) {
            return
        }

        val userMsgId = nextMessageId++
        val aiMsgId = nextMessageId++
        _messages.value = _messages.value + AiChatMessage(userMsgId, isUser = true, text = trimmed)
        _chatStatus.value = AiChatStatus.WaitingForFirstToken

        val promptWithContext = if (conversationHistory.isEmpty()) {
            """
            Context — my real usage stats today:
            ${buildUsageContext(state)}

            My question: $trimmed
            """.trimIndent()
        } else {
            trimmed
        }

        viewModelScope.launch {
            try {
                val replyText = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
                    val chat = model.startChat(history = conversationHistory.toList())
                    val accumulated = StringBuilder()
                    var bubbleAdded = false

                    chat.sendMessageStream(promptWithContext).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            accumulated.append(delta)
                            val partial = accumulated.toString()
                            if (!bubbleAdded) {
                                bubbleAdded = true
                                _chatStatus.value = AiChatStatus.Streaming
                                _messages.value = _messages.value + AiChatMessage(
                                    id = aiMsgId,
                                    isUser = false,
                                    text = partial,
                                    isStreaming = true
                                )
                            } else {
                                _messages.value = _messages.value.map { msg ->
                                    if (msg.id == aiMsgId) msg.copy(text = partial, isStreaming = true) else msg
                                }
                            }
                        }
                    }
                    accumulated.toString()
                }

                if (replyText.isNotBlank()) {
                    _messages.value = _messages.value.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(text = replyText, isStreaming = false) else msg
                    }
                    conversationHistory.add(content("user") { text(promptWithContext) })
                    conversationHistory.add(content("model") { text(replyText) })
                    _chatStatus.value = AiChatStatus.Idle
                    if (BuildConfig.DEBUG) {
                        Log.d(TAG, "AI coach replied (${replyText.length} chars)")
                    }
                } else {
                    _messages.value = _messages.value.filterNot { it.id == aiMsgId }
                    _chatStatus.value = AiChatStatus.Error("Received an empty response. Please try again.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat streaming timed out", e)
                _messages.value = _messages.value.filterNot { it.id == aiMsgId && it.text.isBlank() }
                _chatStatus.value = AiChatStatus.Error("The AI coach timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI coach streaming failed", e)
                _messages.value = _messages.value.filterNot { it.id == aiMsgId && it.text.isBlank() }
                _chatStatus.value = AiChatStatus.Error(
                    formatAiError(e, "Couldn't reach the AI coach right now.")
                )
            }
        }
    }

    fun clearChat() {
        conversationHistory.clear()
        _messages.value = emptyList()
        _chatStatus.value = AiChatStatus.Idle
    }

    private fun buildUsageContext(state: DependencyUiState): String {
        val topApps = if (state.todayApps.isEmpty()) {
            "No apps recorded today yet."
        } else {
            state.todayApps.take(5).joinToString("; ") { app ->
                "${app.appName} (${app.resolvedCategory().label}): ${app.minutes}m, ${app.launchCount} opens, longest ${app.longestSessionMinutes}m"
            }
        }
        val categories = state.todayCategoryBreakdown
            .filter { it.minutes > 0 }
            .joinToString(", ") { "${it.category.label}: ${it.minutes}m" }
            .ifBlank { "None recorded" }

        return """
            - Total screen time today: ${BalanceAnalytics.formatMinutes(state.todayTotalMinutes)} (daily goal: ${state.profile.dailyGoalHours}h)
            - Yesterday total: ${BalanceAnalytics.formatMinutes(state.yesterdayTotalMinutes)}
            - Wellness score: ${state.wellnessScore}/100
            - Total launches: ${state.patterns.totalLaunches}
            - Long sessions (45m+): ${state.patterns.longSessionsCount}
            - Rapid reopens (<15m): ${state.patterns.rapidReopensCount}
            - Focus window (${state.profile.focusStartHour}:00-${state.profile.focusEndHour}:00): ${state.patterns.focusWindowMinutes}m
            - Late-evening usage (after ${state.profile.bedtimeHour}:00): ${state.patterns.lateNightMinutes}m
            - Daily habits completed: ${state.todayCompletedHabits.size}/${BalanceAnalytics.HABITS.size}
            - Category breakdown: $categories
            - Top apps today: $topApps
        """.trimIndent()
    }

    private companion object {
        const val TAG = "WellnessAiVM"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L

        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }
}
