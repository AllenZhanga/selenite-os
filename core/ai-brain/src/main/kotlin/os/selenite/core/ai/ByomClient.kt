package os.selenite.core.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

@Serializable
data class ByomConfig(
    val providerId: String = "deepseek",
    val displayName: String = "DeepSeek",
    val baseUrl: String = "https://api.deepseek.com/v1",
    val model: String = "deepseek-chat",
    val apiKey: String = "",
    val temperature: Double = 0.3,
) {
    val isConfigured: Boolean
        get() = baseUrl.isNotBlank() && model.isNotBlank() && (apiKey.isNotBlank() || isLocalEndpoint())

    private fun isLocalEndpoint(): Boolean {
        val u = baseUrl.lowercase()
        return u.contains("localhost") || u.contains("127.0.0.1") || u.contains("192.168.") || u.contains("10.0.")
    }

    companion object {
        val DEEPSEEK_CHAT = ByomConfig(
            providerId = "deepseek",
            displayName = "DeepSeek",
            baseUrl = "https://api.deepseek.com/v1",
            model = "deepseek-chat",
        )
        val DEEPSEEK_REASONER = ByomConfig(
            providerId = "deepseek-r1",
            displayName = "DeepSeek-R1",
            baseUrl = "https://api.deepseek.com/v1",
            model = "deepseek-reasoner",
            temperature = 0.2,
        )
        val OPENAI_COMPAT = ByomConfig(
            providerId = "openai-compat",
            displayName = "OpenAI 兼容",
            baseUrl = "https://api.openai.com/v1",
            model = "gpt-4.1-mini",
        )
        val OLLAMA_LOCAL = ByomConfig(
            providerId = "ollama-local",
            displayName = "局域网 Ollama",
            baseUrl = "http://192.168.1.10:11434/v1",
            model = "qwen2.5:7b",
        )

        val PRESETS = listOf(DEEPSEEK_CHAT, DEEPSEEK_REASONER, OPENAI_COMPAT, OLLAMA_LOCAL)
    }
}

data class ConnectionCheckResult(
    val success: Boolean,
    val latencyMillis: Long,
    val message: String,
    val modelReply: String = "",
)

interface LlmClient {
    suspend fun complete(
        config: ByomConfig,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int = 1024,
        jsonMode: Boolean = false,
    ): Result<String>

    suspend fun testConnection(config: ByomConfig): ConnectionCheckResult
}

@Serializable
private data class ChatMessage(val role: String, val content: String)

@Serializable
private data class ResponseFormat(val type: String)

@Serializable
private data class ChatCompletionRequest(
    val model: String,
    val messages: List<ChatMessage>,
    val temperature: Double? = null,
    @SerialName("max_tokens") val maxTokens: Int? = null,
    @SerialName("response_format") val responseFormat: ResponseFormat? = null,
    val stream: Boolean = false,
)

@Serializable
private data class ChatChoice(val message: ChatMessage? = null)

@Serializable
private data class ChatCompletionResponse(val choices: List<ChatChoice> = emptyList())

class OpenAiCompatibleLlmClient(
    private val httpClient: OkHttpClient = defaultHttpClient(),
) : LlmClient {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    override suspend fun complete(
        config: ByomConfig,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int,
        jsonMode: Boolean,
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext Result.failure(IllegalStateException("尚未配置 ${config.displayName} API Key"))
        }
        val endpoint = normalizeChatEndpoint(config.baseUrl)
        val isReasoner = config.model.contains("reasoner", ignoreCase = true)

        val payload = ChatCompletionRequest(
            model = config.model.trim(),
            messages = listOf(
                ChatMessage("system", systemPrompt),
                ChatMessage("user", userPrompt),
            ),
            temperature = if (isReasoner) null else config.temperature.coerceIn(0.0, 1.5),
            maxTokens = maxTokens,
            responseFormat = if (jsonMode && !isReasoner) ResponseFormat("json_object") else null,
            stream = false,
        )

        val bodyStr = json.encodeToString(payload)
        val reqBuilder = Request.Builder()
            .url(endpoint)
            .header("Content-Type", "application/json")
            .post(bodyStr.toRequestBody(JSON_MEDIA_TYPE))

        if (config.apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${config.apiKey.trim()}")
        }

        try {
            httpClient.newCall(reqBuilder.build()).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val snippet = rawBody.take(180).replace('\n', ' ')
                    return@withContext Result.failure(
                        IOException("HTTP ${response.code}: ${snippet.ifBlank { response.message }}"),
                    )
                }
                val parsed = json.decodeFromString<ChatCompletionResponse>(rawBody)
                val content = parsed.choices.firstOrNull()?.message?.content?.trim()
                if (content.isNullOrBlank()) {
                    Result.failure(IOException("模型返回内容为空"))
                } else {
                    Result.success(content)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun testConnection(config: ByomConfig): ConnectionCheckResult {
        val start = System.nanoTime()
        val result = complete(
            config = config,
            systemPrompt = "You are a connectivity test. Reply with exactly: OK",
            userPrompt = "ping",
            maxTokens = 16,
            jsonMode = false,
        )
        val elapsedMs = (System.nanoTime() - start) / 1_000_000L
        return result.fold(
            onSuccess = { reply ->
                ConnectionCheckResult(
                    success = true,
                    latencyMillis = elapsedMs,
                    message = "连接成功 · ${config.model} · ${elapsedMs}ms",
                    modelReply = reply.take(40),
                )
            },
            onFailure = { err ->
                ConnectionCheckResult(
                    success = false,
                    latencyMillis = elapsedMs,
                    message = "连接失败：${err.message ?: err::class.simpleName}",
                )
            },
        )
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun normalizeChatEndpoint(baseUrl: String): String {
            val trimmed = baseUrl.trim().trimEnd('/')
            return if (trimmed.endsWith("/chat/completions")) trimmed else "$trimmed/chat/completions"
        }

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}
