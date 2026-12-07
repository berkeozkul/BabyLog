package com.berkeozkul.babylog.sync

import com.berkeozkul.babylog.data.KeyValueDto
import com.berkeozkul.babylog.data.Repository

const val SYNC_URL = "sync_project_url"
const val SYNC_KEY = "sync_anon_key"
const val SYNC_TOKEN = "sync_access_token"
const val SYNC_FAMILY_CODE = "sync_family_code"
const val SYNC_REFRESH = "sync_refresh_token"
/** Bu telefondaki kişinin adı ve rolü: aileyle eşitlenmez, her cihazda ayrıdır. */
const val SYNC_DISPLAY_NAME = "sync_display_name"
const val SYNC_ROLE = "sync_family_role"
private const val SYNC_VERSION = "sync_remote_version"
private const val SYNC_LAST_STATE = "sync_last_state"

class FamilySyncController(val repo: Repository) {
    suspend fun createFamily(url: String, anonKey: String, displayName: String = "", babyNames: String = ""): String {
        val client = SupabaseSyncClient(url, anonKey)
        val token = client.signInAnonymously()
        val code = client.createFamily(displayName, babyNames)
        saveConnection(url, anonKey, token, code)
        repo.setSetting(SYNC_REFRESH, client.refreshToken)
        val state = sanitizeForCloud(repo.exportJson())
        val version = client.pushState(state, 0)
        repo.setSetting(SYNC_VERSION, version.toString())
        repo.setSetting(SYNC_LAST_STATE, state)
        return code
    }

    private var pending: Pair<SupabaseSyncClient, String>? = null

    /** Signs in (once) and checks the code before joining; throws FamilyException. */
    suspend fun previewInvite(url: String, anonKey: String, inviteCode: String): InvitePreview {
        val (client, _) = pending ?: SupabaseSyncClient(url, anonKey).let { c -> (c to c.signInAnonymously()).also { pending = it } }
        return client.previewInvite(inviteCode)
    }

    suspend fun joinFamily(url: String, anonKey: String, inviteCode: String, displayName: String = ""): String {
        val (client, token) = pending ?: SupabaseSyncClient(url, anonKey).let { c -> c to c.signInAnonymously() }
        val code = client.joinFamily(inviteCode, displayName)
        saveConnection(url, anonKey, token, code)
        repo.setSetting(SYNC_REFRESH, client.refreshToken)
        val remote = client.fetchState()
        importRemote(remote)
        return code
    }

    suspend fun syncOnce(): Boolean {
        val client = connected() ?: return false
        val remote = authed(client) { it.fetchState() }
        val localVersion = repo.getSetting(SYNC_VERSION)?.toLongOrNull() ?: 0

        var localState = sanitizeForCloud(repo.exportJson())
        val lastAgreed = repo.getSetting(SYNC_LAST_STATE)
        if (remote.version > localVersion) {
            if (lastAgreed == null || localState == lastAgreed) {
                importRemote(remote)
                return true
            }
            // Bu cihazda gönderilmemiş değişiklik var: buluttakiyle birleştir, sonra gönder.
            val merged = mergeStates(lastAgreed, localState, sanitizeForCloud(remote.state))
            repo.importJson(restoreLocalSyncSettings(merged, syncSettings())).getOrThrow()
            localState = sanitizeForCloud(repo.exportJson())
            val version = runCatching { authed(client) { it.pushState(localState, remote.version) } }.getOrElse {
                // Bu arada başka bir cihaz gönderdi; bir sonraki turda yeniden birleşir.
                repo.setSetting(SYNC_VERSION, remote.version.toString())
                repo.setSetting(SYNC_LAST_STATE, sanitizeForCloud(remote.state))
                return true
            }
            repo.setSetting(SYNC_VERSION, version.toString())
            repo.setSetting(SYNC_LAST_STATE, localState)
            return true
        }

        if (localState != repo.getSetting(SYNC_LAST_STATE)) {
            val version = authed(client) { it.pushState(localState, remote.version) }
            repo.setSetting(SYNC_VERSION, version.toString())
            repo.setSetting(SYNC_LAST_STATE, localState)
            return true
        }
        return false
    }

    suspend fun familyCode(): String? = repo.getSetting(SYNC_FAMILY_CODE)

    /** Runs [block]; if the access token expired (401), refreshes it once, saves it and retries. */
    private suspend fun <T> authed(client: SupabaseSyncClient, block: suspend (SupabaseSyncClient) -> T): T =
        try { block(client) } catch (e: FamilyException) {
            val refresh = repo.getSetting(SYNC_REFRESH)?.takeIf { it.isNotBlank() }
            if (!e.code.endsWith("-401") || refresh == null) throw e
            repo.setSetting(SYNC_TOKEN, client.refresh(refresh))
            repo.setSetting(SYNC_REFRESH, client.refreshToken)
            block(client)
        }

    /** Saves this phone's push token so family members' changes can start its Live Activity. */
    suspend fun registerPushToken(deviceId: String, token: String, kind: String) {
        val client = connected() ?: return
        authed(client) { it.registerPushToken(deviceId, token, kind) }
    }

    suspend fun broadcastLive(body: kotlinx.serialization.json.JsonObject) {
        val client = connected() ?: return
        authed(client) { it.broadcastLive(body) }
    }

    private suspend fun connected(): SupabaseSyncClient? {
        val url = repo.getSetting(SYNC_URL)?.takeIf { it.isNotBlank() } ?: return null
        val key = repo.getSetting(SYNC_KEY)?.takeIf { it.isNotBlank() } ?: return null
        val token = repo.getSetting(SYNC_TOKEN)?.takeIf { it.isNotBlank() } ?: return null
        return SupabaseSyncClient(url, key, token)
    }

    suspend fun familyInfo(): FamilyInfo? = connected()?.let { c -> authed(c) { it.familyInfo() } }

    suspend fun newInviteCode(): String? = connected()?.let { c -> authed(c) { it.newInviteCode() } }?.also { repo.setSetting(SYNC_FAMILY_CODE, it) }

    suspend fun leave() { runCatching { connected()?.leaveFamily() }; disconnect() }

    suspend fun disconnect() {
        syncSettings().forEach { repo.setSetting(it.key, "") }
    }

    private suspend fun saveConnection(url: String, key: String, token: String, code: String) {
        repo.setSetting(SYNC_URL, url.trim().removeSuffix("/"))
        repo.setSetting(SYNC_KEY, key.trim())
        repo.setSetting(SYNC_TOKEN, token)
        repo.setSetting(SYNC_FAMILY_CODE, code)
        repo.setSetting(SYNC_VERSION, "0")
    }

    private suspend fun importRemote(remote: RemoteFamilyState) {
        val result = repo.importJson(restoreLocalSyncSettings(remote.state, syncSettings()))
        result.getOrThrow()
        repo.setSetting(SYNC_VERSION, remote.version.toString())
        repo.setSetting(SYNC_LAST_STATE, sanitizeForCloud(repo.exportJson()))
    }

    private suspend fun syncSettings(): List<KeyValueDto> = listOf(
        SYNC_URL, SYNC_KEY, SYNC_TOKEN, SYNC_REFRESH, SYNC_FAMILY_CODE, SYNC_VERSION, SYNC_LAST_STATE,
        SYNC_DISPLAY_NAME, SYNC_ROLE, "sync_device_id", "sync_mom_sleep_start",
    ).mapNotNull { key -> repo.getSetting(key)?.let { KeyValueDto(key, it) } }
}
