package com.berkeozkul.babylog.sync

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.long

@Serializable
private data class AnonymousSession(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String = "",
)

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
            requestTimeoutMillis = 60_000
            connectTimeoutMillis = 10_000
            socketTimeoutMillis = 60_000
        }
    }

    suspend fun signInAnonymously(): String {
        val resp = http.post("$baseUrl/auth/v1/signup") {
            header("apikey", anonKey)
            contentType(ContentType.Application.Json)
            setBody(JsonObject(emptyMap()))
        }
        if (!resp.status.isSuccess()) {
            val raw = runCatching { resp.body<String>() }.getOrDefault("")
            throw FamilyException(FamilyError.SERVER, "FAM-AUTH-${resp.status.value}", raw.take(300))
        }
        val session: AnonymousSession = resp.body()
        accessToken = session.accessToken
        refreshToken = session.refreshToken
        return session.accessToken
    }

    /** Set after sign-in or refresh; persist it so the session survives the 1-hour access-token expiry. */
    var refreshToken: String = ""
        private set

    /** Swaps a refresh token for a new access token (and a new refresh token). */
    suspend fun refresh(token: String): String {
        val resp = http.post("$baseUrl/auth/v1/token?grant_type=refresh_token") {
            header("apikey", anonKey)
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("refresh_token", JsonPrimitive(token)) })
        }
        if (!resp.status.isSuccess()) {
            val raw = runCatching { resp.body<String>() }.getOrDefault("")
            throw FamilyException(FamilyError.SERVER, "FAM-REFRESH-${resp.status.value}", raw.take(300))
        }
        val session: AnonymousSession = resp.body()
        accessToken = session.accessToken
        refreshToken = session.refreshToken
        return session.accessToken
    }

    suspend fun registerPushToken(deviceId: String, token: String, kind: String) {
        rpc("register_push_token", buildJsonObject {
            put("device_id", JsonPrimitive(deviceId))
            put("push_token", JsonPrimitive(token))
            put("token_kind", JsonPrimitive(kind))
        })
    }

    /** Asks the live-push Edge Function to mirror this live state on the other family phones. */
    suspend fun broadcastLive(body: JsonObject) {
        val resp = http.post("$baseUrl/functions/v1/live-push") {
            header("apikey", anonKey)
            header("Authorization", "Bearer ${requireNotNull(accessToken) { "Oturum açılmadı." }}")
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        if (!resp.status.isSuccess()) {
            val raw = runCatching { resp.body<String>() }.getOrDefault("")
            throw FamilyException(FamilyError.SERVER, "FAM-live-push-${resp.status.value}", raw.take(300))
        }
    }

    suspend fun createFamily(displayName: String, babyNames: String): String = rpc(
        "create_family",
        buildJsonObject { put("display_name", JsonPrimitive(displayName)); put("baby_names", JsonPrimitive(babyNames)) },
    ).jsonPrimitive.content

    suspend fun previewInvite(code: String): InvitePreview {
        val o = rpc("preview_invite", buildJsonObject { put("invite_code", JsonPrimitive(normalizeInviteCode(code))) }).jsonObject
        return InvitePreview(o["inviter"]?.jsonPrimitive?.content.orEmpty(), o["babies"]?.jsonPrimitive?.content.orEmpty())
    }

    /** v3: kodu denetler; hatalı denemeler sunucuda sayılır (5 hatada 15 dk bekleme). */
    suspend fun checkInvite(code: String, deviceId: String): InvitePreview {
        val o = rpc("check_invite", buildJsonObject {
            put("invite_code", JsonPrimitive(normalizeInviteCode(code))); put("device_id", JsonPrimitive(deviceId))
        }).jsonObject
        o["error"]?.jsonPrimitive?.content?.let { e ->
            throw FamilyException(FamilyError.from(e, 400), "FAM-check-$e", o["retry_at"]?.jsonPrimitive?.content.orEmpty())
        }
        val members = (o["members"] as? kotlinx.serialization.json.JsonArray).orEmpty().map { it.jsonPrimitive.content }
        return InvitePreview(o["inviter"]?.jsonPrimitive?.content.orEmpty(), o["babies"]?.jsonPrimitive?.content.orEmpty(), members)
    }

    suspend fun joinFamilyV3(code: String, displayName: String, relation: String, deviceId: String): String = rpc(
        "join_family_v3",
        buildJsonObject {
            put("invite_code", JsonPrimitive(normalizeInviteCode(code))); put("display_name", JsonPrimitive(displayName))
            put("relation", JsonPrimitive(relation)); put("device_id", JsonPrimitive(deviceId))
        },
    ).jsonPrimitive.content

    suspend fun updateMember(memberId: String, relation: String, perms: String) {
        rpc("update_member", buildJsonObject {
            put("member_id", JsonPrimitive(memberId)); put("relation", JsonPrimitive(relation)); put("perms", JsonPrimitive(perms))
        })
    }

    suspend fun removeMember(memberId: String) { rpc("remove_member", buildJsonObject { put("member_id", JsonPrimitive(memberId)) }) }

    suspend fun takeMemberEvents(): List<String> =
        (rpc("take_member_events", JsonObject(emptyMap())) as? kotlinx.serialization.json.JsonArray).orEmpty().map { it.jsonPrimitive.content }

    suspend fun joinFamily(code: String, displayName: String = ""): String = rpc(
        "join_family",
        buildJsonObject { put("invite_code", JsonPrimitive(normalizeInviteCode(code))); put("display_name", JsonPrimitive(displayName)) },
    ).jsonPrimitive.content

    suspend fun newInviteCode(): String = rpc("new_invite_code", JsonObject(emptyMap())).jsonPrimitive.content

    suspend fun familyInfo(): FamilyInfo {
        val o = rpc("get_family_info", JsonObject(emptyMap())).jsonObject
        val members = (o["members"] as? kotlinx.serialization.json.JsonArray).orEmpty().map { el ->
            val m = el.jsonObject
            FamilyMember(
                m["name"]?.jsonPrimitive?.content.orEmpty(), m["role"]?.jsonPrimitive?.content.orEmpty(),
                m["joined_at"]?.jsonPrimitive?.content.orEmpty(),
                m["online"]?.jsonPrimitive?.content == "true", m["me"]?.jsonPrimitive?.content == "true",
                id = m["id"]?.jsonPrimitive?.content.orEmpty(),
                relation = m["relation"]?.jsonPrimitive?.content.orEmpty(),
                perms = m["perms"]?.jsonPrimitive?.content ?: "full",
            )
        }
        return FamilyInfo(o["code"]?.jsonPrimitive?.content.orEmpty(), o["expires_at"]?.jsonPrimitive?.content.orEmpty(), members,
            admin = o["admin"]?.jsonPrimitive?.content == "true")
    }

    suspend fun leaveFamily() { rpc("leave_family", JsonObject(emptyMap())) }

    suspend fun fetchState(): RemoteFamilyState {
        val value = rpc("get_family_state", JsonObject(emptyMap())).jsonObject
        return RemoteFamilyState(
            state = value.getValue("state").jsonPrimitive.content,
            version = value.getValue("version").jsonPrimitive.long,
        )
    }

    /** Yalnızca sürüm (birkaç bayt). Fonksiyon sunucuda yoksa (sync_version.sql çalıştırılmadı) null. */
    suspend fun fetchVersion(): Long? = try {
        rpc("get_family_version", JsonObject(emptyMap())).jsonPrimitive.longOrNull
    } catch (e: FamilyException) { if (e.code.endsWith("-404")) null else throw e }

    /** Anı tepkileri (kalp/yorum). Fonksiyon sunucuda yoksa boş liste. */
    suspend fun reactions(): List<Reaction> = try {
        (rpc("get_reactions", JsonObject(emptyMap())) as? kotlinx.serialization.json.JsonArray).orEmpty().map { el ->
            val o = el.jsonObject
            Reaction(o["milestone"]?.jsonPrimitive?.longOrNull ?: 0, o["kind"]?.jsonPrimitive?.content.orEmpty(),
                o["body"]?.jsonPrimitive?.contentOrNull, o["name"]?.jsonPrimitive?.content.orEmpty(), o["me"]?.jsonPrimitive?.content == "true")
        }
    } catch (e: FamilyException) { if (e.code.endsWith("-404")) emptyList() else throw e }

    suspend fun addReaction(milestone: Long, kind: String, body: String?) {
        rpc("add_reaction", buildJsonObject {
            put("milestone", JsonPrimitive(milestone)); put("kind", JsonPrimitive(kind)); put("body", body?.let { JsonPrimitive(it) } ?: kotlinx.serialization.json.JsonNull)
        })
    }

    suspend fun pushState(state: String, expectedVersion: Long): Long = rpc(
        "update_family_state",
        buildJsonObject {
            put("new_state", JsonPrimitive(state))
            put("expected_version", JsonPrimitive(expectedVersion))
        }
    ).jsonPrimitive.long

    /** v5: tam durum + yama. Sunucuda egress_v5.sql yoksa eski yola düşer. */
    suspend fun pushStateWithPatch(state: String, expectedVersion: Long, patch: String?): Long = try {
        rpc("update_family_state_v5", buildJsonObject {
            put("new_state", JsonPrimitive(state))
            put("expected_version", JsonPrimitive(expectedVersion))
            put("patch", patch?.let { JsonPrimitive(it) } ?: kotlinx.serialization.json.JsonNull)
        }).jsonPrimitive.long
    } catch (e: FamilyException) { if (e.code.endsWith("-404")) pushState(state, expectedVersion) else throw e }

    /** [since]'ten sonraki yamalar; kesintiliyse ya da fonksiyon yoksa null. */
    suspend fun fetchPatches(since: Long): Pair<Long, List<JsonObject>>? = try {
        val o = rpc("get_family_patches", buildJsonObject { put("since", JsonPrimitive(since)) }) as? JsonObject
        o?.let { val v = it["version"]?.jsonPrimitive?.longOrNull ?: return@let null
            v to (it["patches"] as? kotlinx.serialization.json.JsonArray).orEmpty().map { p -> p.jsonObject } }
    } catch (e: FamilyException) { if (e.code.endsWith("-404")) null else throw e }

    /** Fotoğraf deposu var mı (egress_v5.sql çalıştırıldı mı). */
    suspend fun blobsSupported(): Boolean = try { getBlobs(emptyList()); true } catch (e: FamilyException) { if (e.code.endsWith("-404")) false else throw e }

    suspend fun putBlob(hash: String, data: String) {
        rpc("put_blob", buildJsonObject { put("hash", JsonPrimitive(hash)); put("data", JsonPrimitive(data)) })
    }

    suspend fun getBlobs(hashes: List<String>): Map<String, String> =
        (rpc("get_blobs", buildJsonObject { put("hashes", kotlinx.serialization.json.JsonArray(hashes.map { JsonPrimitive(it) })) }) as? JsonObject)
            .orEmpty().mapValues { it.value.jsonPrimitive.content }

    /**
     * Cloudflare R2 için imzalı adresler ([items]: özet → bayt sayısı). "photos" fonksiyonu kurulu ya da
     * ayarlı değilse null: çağıran veritabanı yoluna döner. Diğer hatalar fırlatılır.
     */
    suspend fun photoUrls(op: String, items: Map<String, Int>): Map<String, String>? {
        val resp = http.post("$baseUrl/functions/v1/photos") {
            header("apikey", anonKey)
            header("Authorization", "Bearer ${requireNotNull(accessToken) { "Oturum açılmadı." }}")
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                put("op", JsonPrimitive(op))
                put("items", kotlinx.serialization.json.JsonArray(items.map { (h, n) ->
                    buildJsonObject { put("hash", JsonPrimitive(h)); put("size", JsonPrimitive(n)) }
                }))
            })
        }
        if (!resp.status.isSuccess()) {
            val raw = runCatching { resp.body<String>() }.getOrDefault("")
            if (resp.status.value == 404 || "r2_not_configured" in raw) return null
            throw FamilyException(FamilyError.from(raw, resp.status.value), "FAM-photos-${resp.status.value}", raw.take(300))
        }
        return resp.body<JsonObject>()["urls"]?.jsonObject.orEmpty().mapValues { it.value.jsonPrimitive.content }
    }

    /** Fotoğrafı imzalı adrese doğrudan yükler (oturum bilgisi gönderilmez). */
    suspend fun uploadPhoto(url: String, bytes: ByteArray) {
        val resp = http.put(url) { setBody(io.ktor.http.content.ByteArrayContent(bytes, ContentType.Image.JPEG)) }
        if (!resp.status.isSuccess()) throw FamilyException(FamilyError.SERVER, "FAM-R2-PUT", "${resp.status.value} " + runCatching { resp.body<String>() }.getOrDefault("").take(250))
    }

    /** İmzalı adresten indirir; fotoğraf R2'de yoksa null. */
    suspend fun downloadPhoto(url: String): ByteArray? {
        val resp = http.get(url)
        if (resp.status.value == 404) return null
        if (!resp.status.isSuccess()) throw FamilyException(FamilyError.SERVER, "FAM-R2-GET", "${resp.status.value} " + runCatching { resp.body<String>() }.getOrDefault("").take(250))
        return resp.body<ByteArray>()
    }

    private suspend fun rpc(name: String, body: JsonObject) = http.post("$baseUrl/rest/v1/rpc/$name") {
        header("apikey", anonKey)
        header("Authorization", "Bearer ${requireNotNull(accessToken) { "Oturum açılmadı." }}")
        contentType(ContentType.Application.Json)
        setBody(body)
    }.let { resp ->
        if (!resp.status.isSuccess()) {
            val raw = runCatching { resp.body<String>() }.getOrDefault("")
            val msg = runCatching { json.parseToJsonElement(raw).jsonObject["message"]?.jsonPrimitive?.content }.getOrNull().orEmpty()
                .let { if ("exceed_" in raw) "$it exceed_" else it }
            throw FamilyException(FamilyError.from(msg, resp.status.value), "FAM-$name-${resp.status.value}", raw.take(300))
        }
        resp.body<kotlinx.serialization.json.JsonElement>()
    }
}

data class InvitePreview(val inviter: String, val babies: String, val members: List<String> = emptyList())
data class FamilyMember(
    val name: String, val role: String, val joinedAt: String, val online: Boolean, val me: Boolean,
    val id: String = "", val relation: String = "", val perms: String = "full",
)
data class Reaction(val milestone: Long, val kind: String, val body: String?, val name: String, val me: Boolean)
data class FamilyInfo(val code: String, val expiresAt: String, val members: List<FamilyMember>, val admin: Boolean = false)

/** Bebeğe yakınlık seçenekleri ve varsayılan izinleri (sunucudaki _perms_for ile aynı). */
val FAMILY_RELATIONS = listOf("Anne", "Baba", "Anneanne", "Babaanne", "Dede", "Bakıcı", "Diğer")
fun defaultPerms(relation: String) = when (relation) {
    "Anne", "Baba" -> "full"
    "Anneanne", "Babaanne", "Dede" -> "log_health"
    "Bakıcı" -> "log"
    else -> "read"
}
val PERMS = listOf("full" to "Tam erişim", "log_health" to "Kayıt ekleme ve sağlık", "log" to "Yalnızca kayıt ekleme", "read" to "Salt okunur")
fun permsLabel(p: String) = PERMS.firstOrNull { it.first == p }?.second ?: "Tam erişim"

enum class FamilyError(val title: String, val message: String) {
    INVALID("Kod bulunamadı", "Bu kod bulunamadı. Rakamları kontrol edin ya da yeni bir kod isteyin."),
    EXPIRED("Süresi dolmuş kod", "Bu kodun süresi doldu. Aileyi oluşturan kişiden yeni bir kod isteyin."),
    USED("Kullanılmış kod", "Bu kod başka biri tarafından kullanıldı. Kodlar tek kişiliktir."),
    ALREADY("Zaten bu ailedesiniz", "Bu ailenin kayıtlarını zaten görüyorsunuz."),
    OFFLINE("Bağlantı yok", "İnternete bağlanınca tekrar deneyin. Kod kaybolmaz."),
    RATE_LIMITED("Çok fazla deneme", "5 kez hatalı kod girildi. 15 dakika sonra tekrar deneyin."),
    READ_ONLY("Salt okunur", "Bu ailede yalnızca görüntüleme izniniz var."),
    DELETE_DENIED("Silme izni yok", "Kayıt silmek için tam erişim gerekir; silinen kayıt geri getirildi."),
    SERVER("Bir sorun oluştu", "Bir sorun oluştu, kayıtlarınız etkilenmedi. Birazdan tekrar deneyin."),
    QUOTA("Sunucu kotası doldu", "Eşitleme sunucusunun aylık kotası doldu. Kayıtlarınız telefonda güvende; kota yenilenince kendiliğinden eşitlenir.");

    companion object {
        fun from(msg: String, status: Int) = when {
            status == 402 || "exceed_" in msg -> QUOTA
            "already_member" in msg -> ALREADY
            "rate_limited" in msg -> RATE_LIMITED
            "read_only" in msg -> READ_ONLY
            "delete_not_allowed" in msg -> DELETE_DENIED
            "expired" in msg -> EXPIRED
            msg.trim() == "used" -> USED
            "invalid" in msg -> INVALID
            else -> SERVER
        }
    }
}

class FamilyException(val error: FamilyError, val code: String = "FAM-${error.ordinal + 500}", val detail: String = "") : Exception(error.message)

/** Maps any failure (network, server, parse) to a user-readable [FamilyError]. */
fun Throwable.toFamilyError(): FamilyError = when (this) {
    is FamilyException -> error
    is io.ktor.client.plugins.HttpRequestTimeoutException -> FamilyError.OFFLINE
    else -> if (this::class.simpleName.orEmpty().contains("IOException") || message.orEmpty().contains("resolve", true) ||
        message.orEmpty().contains("connect", true) || message.orEmpty().contains("offline", true)) FamilyError.OFFLINE else FamilyError.SERVER
}
