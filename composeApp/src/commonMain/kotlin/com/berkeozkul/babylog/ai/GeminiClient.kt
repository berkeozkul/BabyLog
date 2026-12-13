package com.berkeozkul.babylog.ai

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class GeminiPart(val text: String? = null, val inlineData: GeminiInlineData? = null)

@Serializable
data class GeminiInlineData(val mimeType: String, val data: String)

@Serializable
data class GeminiContent(val parts: List<GeminiPart>, val role: String? = null)

@Serializable
data class GeminiRequest(val contents: List<GeminiContent>)

@Serializable
data class GeminiCandidate(val content: GeminiContent? = null)

@Serializable
data class GeminiError(val message: String? = null)

@Serializable
data class GeminiResponse(
    val candidates: List<GeminiCandidate> = emptyList(),
    val error: GeminiError? = null,
)

/**
 * Google AI Studio'nun ücretsiz katmanıyla çalışır.
 * Anahtar kullanıcının kendi anahtarıdır; cihazda saklanır, uygulamayla dağıtılmaz.
 */
class GeminiClient(private val apiKey: String) {
    private val http = HttpClient {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true; explicitNulls = false })
        }
        install(HttpTimeout) {
            // Gemini "düşünen" modellerde yanıt 10 sn'yi rahat aşabiliyor
            requestTimeoutMillis = 120_000
            connectTimeoutMillis = 20_000
            socketTimeoutMillis = 120_000
        }
    }

    /**
     * [imageJpeg] verilirse istek çok kipli (metin + görsel) gider. Görsel yalnız bu istekte
     * gönderilir; uygulama onu hiçbir yerde saklamaz.
     */
    suspend fun generate(prompt: String, imageJpeg: ByteArray? = null): String {
        var last: Exception? = null
        for (model in MODELS) {
            try {
                return generateWith(model, prompt, imageJpeg)
            } catch (e: ModelUnavailable) {
                last = e
            }
        }
        throw IllegalStateException("Asistan modeline şu an ulaşılamıyor. Lütfen daha sonra tekrar deneyin.", last)
    }

    private class ModelUnavailable(msg: String) : Exception(msg)

    @OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
    private suspend fun generateWith(model: String, prompt: String, imageJpeg: ByteArray?): String {
        val response: GeminiResponse = http.post(
            "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
        ) {
            header("x-goog-api-key", apiKey)
            contentType(ContentType.Application.Json)
            val parts = buildList {
                if (imageJpeg != null) add(GeminiPart(inlineData = GeminiInlineData("image/jpeg", kotlin.io.encoding.Base64.encode(imageJpeg))))
                add(GeminiPart(text = prompt))
            }
            setBody(GeminiRequest(listOf(GeminiContent(parts))))
        }.body()

        response.error?.let { err ->
            val m = err.message.orEmpty()
            if (m.contains("no longer available", true) || m.contains("not found", true) || m.contains("not supported", true)) {
                throw ModelUnavailable(m)
            }
            throw IllegalStateException(m.ifBlank { "Asistan isteği başarısız oldu." })
        }
        return response.candidates.firstOrNull()
            ?.content?.parts?.mapNotNull { it.text }?.joinToString("")?.ifBlank { null }
            ?.trim()
            ?: throw IllegalStateException("Asistandan boş yanıt geldi.")
    }

    private companion object {
        /** Sırayla denenir; biri kaldırılırsa bir sonrakine geçilir. */
        val MODELS = listOf("gemini-3.5-flash-lite", "gemini-flash-lite-latest", "gemini-flash-latest")
    }
}
