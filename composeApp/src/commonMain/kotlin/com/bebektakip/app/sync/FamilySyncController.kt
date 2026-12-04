package com.bebektakip.app.sync

import com.bebektakip.app.data.KeyValueDto
import com.bebektakip.app.data.Repository

const val SYNC_URL = "sync_project_url"
const val SYNC_KEY = "sync_anon_key"
const val SYNC_TOKEN = "sync_access_token"
const val SYNC_FAMILY_CODE = "sync_family_code"
private const val SYNC_VERSION = "sync_remote_version"
private const val SYNC_LAST_STATE = "sync_last_state"

class FamilySyncController(private val repo: Repository) {
    suspend fun createFamily(url: String, anonKey: String, displayName: String = "", babyNames: String = ""): String {
        val client = SupabaseSyncClient(url, anonKey)
        val token = client.signInAnonymously()
        val code = client.createFamily(displayName, babyNames)
        saveConnection(url, anonKey, token, code)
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
        val remote = client.fetchState()
        importRemote(remote)
        return code
    }

    suspend fun syncOnce(): Boolean {
        val url = repo.getSetting(SYNC_URL)?.takeIf { it.isNotBlank() } ?: return false
        val key = repo.getSetting(SYNC_KEY)?.takeIf { it.isNotBlank() } ?: return false
        val token = repo.getSetting(SYNC_TOKEN)?.takeIf { it.isNotBlank() } ?: return false
        val client = SupabaseSyncClient(url, key, token)
        val remote = client.fetchState()
        val localVersion = repo.getSetting(SYNC_VERSION)?.toLongOrNull() ?: 0

        if (remote.version > localVersion) {
            importRemote(remote)
            return true
        }

        val localState = sanitizeForCloud(repo.exportJson())
        if (localState != repo.getSetting(SYNC_LAST_STATE)) {
            val version = client.pushState(localState, remote.version)
            repo.setSetting(SYNC_VERSION, version.toString())
            repo.setSetting(SYNC_LAST_STATE, localState)
            return true
        }
        return false
    }

    suspend fun familyCode(): String? = repo.getSetting(SYNC_FAMILY_CODE)

    private suspend fun connected(): SupabaseSyncClient? {
        val url = repo.getSetting(SYNC_URL)?.takeIf { it.isNotBlank() } ?: return null
        val key = repo.getSetting(SYNC_KEY)?.takeIf { it.isNotBlank() } ?: return null
        val token = repo.getSetting(SYNC_TOKEN)?.takeIf { it.isNotBlank() } ?: return null
        return SupabaseSyncClient(url, key, token)
    }

    suspend fun familyInfo(): FamilyInfo? = connected()?.familyInfo()

    suspend fun newInviteCode(): String? = connected()?.newInviteCode()?.also { repo.setSetting(SYNC_FAMILY_CODE, it) }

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
        SYNC_URL, SYNC_KEY, SYNC_TOKEN, SYNC_FAMILY_CODE, SYNC_VERSION, SYNC_LAST_STATE
    ).mapNotNull { key -> repo.getSetting(key)?.let { KeyValueDto(key, it) } }
}
