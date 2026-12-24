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
private const val JOIN_FAILS = "sync_join_fails"
private const val SYNC_BLOB_MODE = "sync_blob_mode"
private const val SYNC_BLOBS_UP = "sync_blobs_up"
private const val PHOTO_BATCH = 20
private const val LOCK_MS = 15 * 60_000L

private var lastSilentPush = 0L
private val refCache = mutableMapOf<String, String>()

class FamilySyncController(val repo: Repository) {
    suspend fun createFamily(url: String, anonKey: String, displayName: String = "", babyNames: String = ""): String {
        val client = SupabaseSyncClient(url, anonKey)
        val token = client.signInAnonymously()
        val code = client.createFamily(displayName, babyNames)
        saveConnection(url, anonKey, token, code)
        repo.setSetting(SYNC_REFRESH, client.refreshToken)
        ensureBlobMode(client)
        val state = cloudState()
        val version = push(client, state, 0, null)
        repo.setSetting(SYNC_VERSION, version.toString()); FamilyRealtime.notifyChanged(); silentPush()
        repo.setSetting(SYNC_LAST_STATE, state)
        return code
    }

    private var pending: Pair<SupabaseSyncClient, String>? = null

    /** Signs in (once) and checks the code before joining; throws FamilyException. */
    suspend fun previewInvite(url: String, anonKey: String, inviteCode: String): InvitePreview {
        lockedUntil()?.let { throw FamilyException(FamilyError.RATE_LIMITED) }
        val (client, _) = pending ?: SupabaseSyncClient(url, anonKey).let { c -> (c to c.signInAnonymously()).also { pending = it } }
        return try {
            client.checkInvite(inviteCode, com.berkeozkul.babylog.live.LivePush.deviceId(repo)).also { repo.setSetting(JOIN_FAILS, "") }
        } catch (e: FamilyException) {
            if (e.error in listOf(FamilyError.INVALID, FamilyError.EXPIRED, FamilyError.USED)) noteFailure()
            throw e
        }
    }

    /** Cihazda da sayılır: 15 dk içinde 5 hatalı denemeden sonra bekleme bitimi (epoch ms), yoksa null. */
    suspend fun lockedUntil(): Long? {
        val now = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
        val recent = failures().filter { it > now - LOCK_MS }
        return if (recent.size >= 5) recent.max() + LOCK_MS else null
    }

    private suspend fun failures() = repo.getSetting(JOIN_FAILS).orEmpty().split(',').mapNotNull { it.toLongOrNull() }

    private suspend fun noteFailure() {
        val now = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
        repo.setSetting(JOIN_FAILS, (failures().filter { it > now - LOCK_MS } + now).joinToString(","))
    }

    /** Bu telefondaki kayıt sayısı (katılmadan önce ne yapılacağını sormak için). */
    suspend fun localRecords(): Int = localRecordCount(repo.exportJson())

    enum class LocalMode { MERGE, REPLACE }

    /**
     * v3 katılım: onay yok, izinler role göre sunucuda atanır. [mode] MERGE: yerel kayıtlar aile verisine
     * eklenir (aynı zaman damgalı kopyalar atlanır) ve gönderilir; REPLACE: yerel kayıtlar silinip aile verisi gelir
     * (yedek, çağıran tarafından önceden dosyaya aktarılır).
     */
    suspend fun joinFamilyDirect(url: String, anonKey: String, inviteCode: String, displayName: String, relation: String, mode: LocalMode): String {
        val (client, token) = pending ?: SupabaseSyncClient(url, anonKey).let { c -> c to c.signInAnonymously() }
        val local = repo.exportJson()
        val code = client.joinFamilyV3(inviteCode, displayName, relation, com.berkeozkul.babylog.live.LivePush.deviceId(repo))
        saveConnection(url, anonKey, token, code)
        repo.setSetting(SYNC_REFRESH, client.refreshToken)
        repo.setSetting(SYNC_ROLE, relation)
        ensureBlobMode(client)
        val remote = resolved(client, client.fetchState())
        val keep = syncSettings()
        val state = if (mode == LocalMode.MERGE) mergeLocalIntoFamily(remote.state, local) else remote.state
        repo.wipeRecords()
        repo.importJson(restoreLocalSyncSettings(state, keep)).getOrThrow()
        if (mode == LocalMode.MERGE && localRecordCount(local) > 0 && relation.let(::defaultPerms) != "read") {
            val merged = cloudState()
            val v = runCatching { push(client, merged, remote.version, null) }.getOrNull()
            repo.setSetting(SYNC_VERSION, (v ?: remote.version).toString())
            repo.setSetting(SYNC_LAST_STATE, if (v != null) merged else cloudOf(remote.state))
        } else {
            repo.setSetting(SYNC_VERSION, remote.version.toString())
            repo.setSetting(SYNC_LAST_STATE, cloudState())
        }
        pending = null
        return code
    }

    suspend fun updateMember(memberId: String, relation: String, perms: String) {
        connected()?.let { c -> authed(c) { it.updateMember(memberId, relation, perms) } }
    }

    suspend fun removeMember(memberId: String) { connected()?.let { c -> authed(c) { it.removeMember(memberId) } } }

    /** Yönetici için: görülmemiş "X aileye katıldı" olayları. */
    suspend fun takeMemberEvents(): List<String> = runCatching { connected()?.let { c -> authed(c) { it.takeMemberEvents() } } }.getOrNull().orEmpty()

    suspend fun joinFamily(url: String, anonKey: String, inviteCode: String, displayName: String = ""): String {
        val (client, token) = pending ?: SupabaseSyncClient(url, anonKey).let { c -> c to c.signInAnonymously() }
        val code = client.joinFamily(inviteCode, displayName)
        saveConnection(url, anonKey, token, code)
        repo.setSetting(SYNC_REFRESH, client.refreshToken)
        ensureBlobMode(client)
        val remote = resolved(client, client.fetchState())
        importRemote(remote)
        return code
    }

    suspend fun syncOnce(): Boolean {
        val keys = listOf(
            com.berkeozkul.babylog.live.NURSING_KEY, com.berkeozkul.babylog.live.NURSING_PAUSED_KEY,
            com.berkeozkul.babylog.live.NURSING_SIDES_KEY, com.berkeozkul.babylog.live.PUMP_KEY,
        )
        val before = keys.map { repo.getSetting(it).orEmpty() }
        val ok = try { SyncKick.syncing = true; syncInner() } finally { SyncKick.syncing = false }
        runCatching { enforceMomPrivacy() }
        // Eşim emzirmeyi bitirdi/başlattıysa bu telefondaki kart hemen güncellensin.
        if (keys.map { repo.getSetting(it).orEmpty() } != before) com.berkeozkul.babylog.live.LiveBackground.refresh()
        // Kilit ekranı kartı (Live Activity / bildirim) ekran kapalıyken de eşlensin.
        com.berkeozkul.babylog.live.LiveBackground.recompute(repo)
        return ok
    }

    private suspend fun syncInner(): Boolean {
        val client = connected() ?: return false
        runCatching { authed(client) { ensureBlobMode(it) } }
        val localVersion = repo.getSetting(SYNC_VERSION)?.toLongOrNull() ?: 0
        // Önce yalnızca sürümü sor: bulut değişmediyse tüm durumu indirme (veri kotası).
        val remoteVersion = runCatching { authed(client) { it.fetchVersion() } }.getOrNull()
        if (remoteVersion != null && remoteVersion == localVersion) {
            val local = cloudState()
            if (local == repo.getSetting(SYNC_LAST_STATE)) return false
            val base = repo.getSetting(SYNC_LAST_STATE)
            val pushed = runCatching { authed(client) { push(it, local, remoteVersion, base) } }.getOrElse { if (it.toFamilyError() == FamilyError.QUOTA) throw it; null }
            if (pushed != null) {
                repo.setSetting(SYNC_VERSION, pushed.toString()); FamilyRealtime.notifyChanged(); silentPush()
                repo.setSetting(SYNC_LAST_STATE, local)
                return true
            }
            // Çakışma ya da salt okunur: aşağıdaki tam yol halleder.
        }
        val remote = authed(client) { fetchRemote(it, localVersion, remoteVersion) }

        var localState = cloudState()
        val lastAgreed = repo.getSetting(SYNC_LAST_STATE)
        if (remote.version > localVersion) {
            if (lastAgreed == null || localState == lastAgreed) {
                importRemote(remote)
                return true
            }
            // Bu cihazda gönderilmemiş değişiklik var: buluttakiyle birleştir, sonra gönder.
            val merged = mergeStates(lastAgreed, localState, cloudOf(remote.state))
            repo.importJson(keepPrivate(restoreLocalSyncSettings(merged, syncSettings())), replace = true).getOrThrow()
            localState = cloudState()
            val remoteCloud = cloudOf(remote.state)
            val version = runCatching { authed(client) { push(it, localState, remote.version, remoteCloud) } }.getOrElse {
                // Bu arada başka bir cihaz gönderdi; bir sonraki turda yeniden birleşir.
                repo.setSetting(SYNC_VERSION, remote.version.toString())
                repo.setSetting(SYNC_LAST_STATE, cloudOf(remote.state))
                return true
            }
            repo.setSetting(SYNC_VERSION, version.toString()); FamilyRealtime.notifyChanged(); silentPush()
            repo.setSetting(SYNC_LAST_STATE, localState)
            return true
        }

        if (localState != repo.getSetting(SYNC_LAST_STATE)) {
            val version = try { authed(client) { push(it, localState, remote.version, lastAgreed) } } catch (e: FamilyException) {
                // Salt okunur üye: yerel değişiklikler aileye gitmez, aile verisi geri yüklenir.
                if (e.error != FamilyError.READ_ONLY && e.error != FamilyError.DELETE_DENIED) throw e
                // Salt okunur ya da silme izni yok: bulut durumu geri yüklenir (silinen kayıt geri gelir).
                if (e.error == FamilyError.DELETE_DENIED) {
                    // Silinenleri geri getir, yerelde eklenenleri koru: boş tabana göre birleşim (hiçbir şey silinmez).
                    val union = mergeStates("{}", localState, cloudOf(remote.state))
                    repo.importJson(keepPrivate(restoreLocalSyncSettings(union, syncSettings())), replace = true).getOrThrow()
                    repo.setSetting(SYNC_VERSION, remote.version.toString())
                    repo.setSetting(SYNC_LAST_STATE, cloudOf(remote.state))
                    return true
                }
                repo.wipeRecords(); importRemote(remote); return true
            }
            repo.setSetting(SYNC_VERSION, version.toString()); FamilyRealtime.notifyChanged(); silentPush()
            repo.setSetting(SYNC_LAST_STATE, localState)
            return true
        }
        return false
    }

    suspend fun reactions(): List<Reaction> = connected()?.let { c -> authed(c) { it.reactions() } }.orEmpty()
    suspend fun addReaction(milestone: Long, kind: String, body: String? = null) { connected()?.let { c -> authed(c) { it.addReaction(milestone, kind, body) } } }

    suspend fun familyCode(): String? = repo.getSetting(SYNC_FAMILY_CODE)

    /** Kapalı telefonlar için sessiz push; art arda kayıtlarda en fazla 15 sn'de bir (Apple da kısar). */
    private suspend fun silentPush() {
        val now = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
        if (now - lastSilentPush < 15_000) return
        lastSilentPush = now
        val body = kotlinx.serialization.json.buildJsonObject {
            put("sync", kotlinx.serialization.json.JsonPrimitive(true))
            put("device_id", kotlinx.serialization.json.JsonPrimitive(com.berkeozkul.babylog.live.LivePush.deviceId(repo)))
        }
        runCatching { broadcastLive(body) }
    }

    /** Anlık kanal için bağlantı bilgisi (url, anahtar, oturum). */
    suspend fun realtimeParams(): Triple<String, String, String>? {
        if (familyCode().isNullOrBlank()) return null
        val url = repo.getSetting(SYNC_URL)?.takeIf { it.isNotBlank() } ?: return null
        val key = repo.getSetting(SYNC_KEY)?.takeIf { it.isNotBlank() } ?: return null
        val token = repo.getSetting(SYNC_TOKEN)?.takeIf { it.isNotBlank() } ?: return null
        return Triple(url, key, token)
    }

    /** Ailenin anlık kanal adı (eşitlenen ayar); yoksa bu telefon üretir ve aileye gider. */
    suspend fun realtimeChannel(): String? {
        if (familyCode().isNullOrBlank()) return null
        repo.getSetting(FamilyRealtime.CHANNEL_KEY)?.takeIf { it.isNotBlank() }?.let { return it }
        val id = (1..24).map { "abcdefghijklmnopqrstuvwxyz0123456789".random(kotlin.random.Random.Default) }.joinToString("")
        repo.setSetting(FamilyRealtime.CHANNEL_KEY, id)
        return id
    }

    /** Anne bölümü bir telefonda gizlendiyse anne kayıtları buluta gitmez. */
    private suspend fun momPrivate() = !repo.getSetting(MOM_PRIVATE_DEVICE).isNullOrBlank()
    private suspend fun cloudOf(json: String) = sanitizeForCloud(json)
        .let { if (blobMode()) blobify(it, ::toBlobRef) else shrinkPhotosForCloud(it) }
        .let { if (momPrivate()) stripMom(it) else it }

    // ---- Veri kotası: fotoğraflar ayrı depoda, değişiklikler yama olarak ----

    private suspend fun blobMode() = repo.getSetting(SYNC_BLOB_MODE)?.startsWith("1") == true

    /** Sunucuda egress_v5.sql var mı; yoksa saatte bir yeniden bakılır. */
    private suspend fun ensureBlobMode(client: SupabaseSyncClient) {
        val cur = repo.getSetting(SYNC_BLOB_MODE).orEmpty()
        if (cur.startsWith("1")) return
        val now = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
        if (cur.startsWith("0|") && now - (cur.removePrefix("0|").toLongOrNull() ?: 0) < 3_600_000) return
        repo.setSetting(SYNC_BLOB_MODE, if (client.blobsSupported()) "1" else "0|$now")
    }

    /** Fotoğrafın bulut özeti: zaten buluttan gelmişse olduğu gibi, değilse küçültülüp yerel depoya yazılır. */
    private suspend fun toBlobRef(b64: String): String {
        val key = "${b64.length}:${b64.hashCode()}"
        refCache[key]?.let { return it }
        return toBlobRefSlow(b64).also { refCache[key] = it }
    }

    private suspend fun toBlobRefSlow(b64: String): String {
        val direct = blobHash(b64)
        if (repo.blobHas(direct)) return direct
        val small = shrunk(b64)
        val h = blobHash(small)
        repo.blobPut(h, small)
        return h
    }

    private suspend fun uploadedBlobs() = repo.getSetting(SYNC_BLOBS_UP).orEmpty().split(',').filter { it.isNotBlank() }.toSet()

    /** Bulutta olduğu bilinen fotoğraflar; bir daha yüklenmez. */
    private suspend fun markUploaded(hashes: Collection<String>) {
        val done = uploadedBlobs()
        if (!done.containsAll(hashes)) repo.setSetting(SYNC_BLOBS_UP, (done + hashes).joinToString(","))
    }

    /** Yeni fotoğrafları R2'ye (kurulu değilse veritabanına) bir kez yükler. */
    @OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
    private suspend fun uploadBlobs(client: SupabaseSyncClient, state: String) {
        val todo = blobRefs(state) - uploadedBlobs()
        todo.chunked(PHOTO_BATCH).forEach { part ->
            val data = part.mapNotNull { h -> repo.blobGet(h)?.let { h to it } }.toMap()
            if (data.isEmpty()) return@forEach
            val bytes = data.mapValues { kotlin.io.encoding.Base64.decode(it.value) }
            val urls = client.photoUrls("put", bytes.mapValues { it.value.size })
            data.forEach { (h, b64) ->
                if (urls == null) client.putBlob(h, b64)
                else client.uploadPhoto(urls.getValue(h), bytes.getValue(h))
                markUploaded(listOf(h))
            }
        }
    }

    /** Eksik fotoğrafları indirir: önce R2, orada olmayanlar için veritabanı (R2'den önce yüklenenler). */
    @OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
    private suspend fun downloadBlobs(client: SupabaseSyncClient, hashes: List<String>) {
        hashes.chunked(PHOTO_BATCH).forEach { part ->
            val left = part.toMutableList()
            client.photoUrls("get", part.associateWith { 0 })?.forEach { (h, url) ->
                client.downloadPhoto(url)?.let { repo.blobPut(h, kotlin.io.encoding.Base64.encode(it)); left -= h }
            }
            if (left.isNotEmpty()) client.getBlobs(left).forEach { (h, d) -> repo.blobPut(h, d) }
        }
    }

    /** Fotoğrafları yükler, sonra tam durumu ve [base]'e göre yamayı gönderir. */
    private suspend fun push(client: SupabaseSyncClient, state: String, expected: Long, base: String?): Long {
        uploadBlobs(client, state)
        val patch = base?.let { runCatching { diffStates(it, state) }.getOrNull() }
        return client.pushStateWithPatch(state, expected, patch)
    }

    /** Uzak durum: mümkünse son anlaşılan duruma yamalar uygulanır, değilse tamamı indirilir. */
    private suspend fun fetchRemote(client: SupabaseSyncClient, localVersion: Long, remoteVersion: Long?): RemoteFamilyState {
        val base = repo.getSetting(SYNC_LAST_STATE)
        if (base != null && remoteVersion != null && remoteVersion > localVersion && localVersion > 0) {
            val p = client.fetchPatches(localVersion)
            if (p != null) applyPatches(base, p.second)?.let { return resolved(client, RemoteFamilyState(it, p.first)) }
        }
        return resolved(client, client.fetchState())
    }

    /** Durumdaki fotoğraf başvurularını yerel depodan (eksikse buluttan bir kez) çözer. */
    private suspend fun resolved(client: SupabaseSyncClient, remote: RemoteFamilyState): RemoteFamilyState {
        val refs = blobRefs(remote.state)
        if (refs.isEmpty()) return remote
        val missing = refs.filterNot { repo.blobHas(it) }
        if (missing.isNotEmpty()) downloadBlobs(client, missing)
        val state = resolveBlobs(remote.state) { h -> repo.blobGet(h) ?: throw FamilyException(FamilyError.SERVER, "FAM-BLOB", "Fotoğraf bulunamadı: $h") }
        markUploaded(refs) // aile durumunda geçiyorsa zaten buluttadır; bu telefon yeniden yüklemesin
        return remote.copy(state = state)
    }
    private suspend fun cloudState() = cloudOf(repo.exportJson())

    /** Gizleyen telefon değilsek, eşitlemeyle gelmiş eski anne kayıtlarını bu cihazdan kaldır. */
    private suspend fun enforceMomPrivacy() {
        val owner = repo.getSetting(MOM_PRIVATE_DEVICE)?.takeIf { it.isNotBlank() } ?: return
        if (owner != com.berkeozkul.babylog.live.LivePush.deviceId(repo)) repo.deleteMomData()
    }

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
        connectionKeys.forEach { if (repo.getSetting(it) != null) repo.setSetting(it, "") }
    }

    private suspend fun saveConnection(url: String, key: String, token: String, code: String) {
        repo.setSetting(SYNC_URL, url.trim().removeSuffix("/"))
        repo.setSetting(SYNC_KEY, key.trim())
        repo.setSetting(SYNC_TOKEN, token)
        repo.setSetting(SYNC_FAMILY_CODE, code)
        repo.setSetting(SYNC_VERSION, "0")
        repo.setSetting(SYNC_BLOBS_UP, "") // yeni ailede fotoğraflar yeniden yüklenmeli
    }

    private suspend fun importRemote(remote: RemoteFamilyState) {
        val result = repo.importJson(keepPrivate(restoreLocalSyncSettings(remote.state, syncSettings())), replace = true)
        result.getOrThrow()
        repo.setSetting(SYNC_VERSION, remote.version.toString())
        repo.setSetting(SYNC_LAST_STATE, cloudState())
    }

    /** Buluta gitmeyen anne kayıtları (anne bölümü bu telefonda gizliyse) tam değiştirmede korunur. */
    private suspend fun keepPrivate(json: String): String {
        if (!momPrivate()) return json
        val j = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val incoming = j.decodeFromString<com.berkeozkul.babylog.data.BackupData>(json)
        val local = j.decodeFromString<com.berkeozkul.babylog.data.BackupData>(repo.exportJson())
        return j.encodeToString(com.berkeozkul.babylog.data.BackupData.serializer(), incoming.copy(
            events = incoming.events.filterNot { it.type in MOM_EVENT_TYPES } + local.events.filter { it.type in MOM_EVENT_TYPES },
            care = incoming.care.filterNot { it.key.startsWith("mom_") } + local.care.filter { it.key.startsWith("mom_") },
        ))
    }

    /** Bu cihaza ait tüm "sync_" ayarları: buluttan gelen durum yazılırken korunur. */
    private suspend fun syncSettings(): List<KeyValueDto> =
        repo.settingsWithPrefix(SYNC_PREFIX).map { (k, v) -> KeyValueDto(k, v) }

    /** Aileden ayrılınca silinen bağlantı ayarları (sabitlenenler gibi kişisel tercihler kalır). */
    private val connectionKeys = listOf(
        SYNC_URL, SYNC_KEY, SYNC_TOKEN, SYNC_REFRESH, SYNC_FAMILY_CODE, SYNC_VERSION, SYNC_LAST_STATE,
        SYNC_DISPLAY_NAME, SYNC_ROLE, "sync_mom_sleep_start", JOIN_FAILS, SYNC_BLOB_MODE, SYNC_BLOBS_UP,
    )
}
