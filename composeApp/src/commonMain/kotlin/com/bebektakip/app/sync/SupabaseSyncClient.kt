package com.bebektakip.app.sync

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
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

@Serializable
private data class AnonymousSession(@SerialName("access_token") val accessToken: String)

data class RemoteFamilyState(val state: String, val version: Long)

class SupabaseSyncClient(
    projectUrl: String,
    private val anonKey: String,
    private var accessToken: String? = null,
) {
    private val baseUrl = projectUrl.trim().removeSuffix("/")
    private val json = Json { ignoreUnknownKeys = true }
    private val http = HttpClient {
        install(ContentNegotiation) { json(json) }
        install(HttpTimeout) {
            requestTimeoutMillis = 20_000
            connectTimeoutMillis = 10_000
            socketTimeoutMillis = 20_000
        }
    }

    suspend fun signInAnonymously(): String {
        val session: AnonymousSession = http.post("$baseUrl/auth/v1/signup") {
            header("apikey", anonKey)
            contentType(ContentType.Application.Json)
            setBody(JsonObject(emptyMap()))
        }.body()
        accessToken = session.accessToken
        return session.accessToken
    }

    suspend fun createFamily(): String = rpc("create_family", JsonObject(emptyMap()))
        .jsonPrimitive.content

    suspend fun joinFamily(code: String): String = rpc(
        "join_family",
        buildJsonObject { put("invite_code", JsonPrimitive(normalizeInviteCode(code))) }
    ).jsonPrimitive.content

    suspend fun fetchState(): RemoteFamilyState {
        val value = rpc("get_family_state", JsonObject(emptyMap())).jsonObject
        return RemoteFamilyState(
            state = value.getValue("state").jsonPrimitive.content,
            version = value.getValue("version").jsonPrimitive.long,
        )
    }

    suspend fun pushState(state: String, expectedVersion: Long): Long = rpc(
        "update_family_state",
        buildJsonObject {
            put("new_state", JsonPrimitive(state))
            put("expected_version", JsonPrimitive(expectedVersion))
        }
    ).jsonPrimitive.long

    private suspend fun rpc(name: String, body: JsonObject) = http.post("$baseUrl/rest/v1/rpc/$name") {
        header("apikey", anonKey)
        header("Authorization", "Bearer ${requireNotNull(accessToken) { "Oturum açılmadı." }}")
        contentType(ContentType.Application.Json)
        setBody(body)
    }.body<kotlinx.serialization.json.JsonElement>()
}
