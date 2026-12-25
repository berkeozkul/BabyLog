package com.berkeozkul.babylog.data

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOneOrNull
import com.berkeozkul.babylog.db.Baby
import com.berkeozkul.babylog.db.BebekDb
import com.berkeozkul.babylog.db.CareDone
import com.berkeozkul.babylog.db.DevDone
import com.berkeozkul.babylog.db.ToothDone
import com.berkeozkul.babylog.db.Event
import com.berkeozkul.babylog.db.Growth
import com.berkeozkul.babylog.db.DoctorItem
import com.berkeozkul.babylog.db.Milestone
import com.berkeozkul.babylog.db.MilkBag
import com.berkeozkul.babylog.db.VaccineDone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.Json

@OptIn(ExperimentalCoroutinesApi::class)
class Repository(private val driverFactory: DriverFactory) {
    private val db = BebekDb(driverFactory.createDriver())
    private val q = db.bebekQueries
    private val activeBabyId = MutableStateFlow(
        q.getSetting("active_baby_id").executeAsOneOrNull()?.toLongOrNull()
            ?: q.selectBaby().executeAsOneOrNull()?.id
            ?: 0L
    )

    fun baby(): Flow<Baby?> = activeBabyId.flatMapLatest { id ->
        q.selectBabyById(id).asFlow().mapToOneOrNull(Dispatchers.Default)
    }

    fun babies(): Flow<List<Baby>> = q.allBabies().asFlow().mapToList(Dispatchers.Default)

    suspend fun selectBaby(id: Long) = withContext(Dispatchers.Default) {
        q.setSetting("active_baby_id", id.toString())
        activeBabyId.value = id
    }

    suspend fun addBaby(name: String, birthDate: String, gender: String?) = withContext(Dispatchers.Default) {
        q.insertBaby(name, birthDate, gender)
        selectBaby(q.allBabies().executeAsList().last().id)
    }

    suspend fun saveBaby(name: String, birthDate: String, gender: String?) =
        withContext(Dispatchers.Default) {
            val existing = q.selectBabyById(activeBabyId.value).executeAsOneOrNull()
            if (existing == null) {
                q.insertBaby(name, birthDate, gender)
                selectBaby(q.allBabies().executeAsList().last().id)
            } else q.updateBaby(name, birthDate, gender, existing.id)
        }

    suspend fun updateBabyById(id: Long, name: String, birthDate: String, gender: String?) = withContext(Dispatchers.Default) {
        q.updateBaby(name, birthDate, gender, id)
    }

    /** Bebeği ve ona ait tüm kayıtları siler; aktifse kalan ilk bebeğe geçer. */
    suspend fun deleteBaby(id: Long) = withContext(Dispatchers.Default) {
        q.transaction {
            q.deleteBabyEvents(id); q.deleteBabyGrowth(id); q.deleteBabyVaccines(id); q.deleteBabyMilestones(id)
            q.deleteBabyCare(id); q.deleteBabyTeeth(id); q.deleteBabyDev(id); q.deleteBabyDoctor(id)
            q.deleteBaby(id)
        }
        if (activeBabyId.value == id) selectBaby(q.allBabies().executeAsList().firstOrNull()?.id ?: 0L)
    }

    fun eventsForDay(day: LocalDate): Flow<List<Event>> =
        activeBabyId.flatMapLatest { q.eventsForDay(it, "$day%").asFlow().mapToList(Dispatchers.Default) }

    suspend fun addEvent(type: String, detail: String?) { addEventReturningId(type, detail) }

    suspend fun deleteEvent(id: Long) = withContext(Dispatchers.Default) {
        q.deleteEvent(id).also { com.berkeozkul.babylog.sync.SyncKick.kick() }
    }

    suspend fun restoreEvent(event: Event) = withContext(Dispatchers.Default) {
        q.insertEvent(event.babyId, event.type, event.at, event.detail, event.author)
    }

    suspend fun updateEventDetail(id: Long, detail: String?) = withContext(Dispatchers.Default) {
        q.updateEventDetail(detail, id).also { com.berkeozkul.babylog.sync.SyncKick.kick() }
    }

    suspend fun updateEvent(id: Long, at: String, detail: String?) =
        withContext(Dispatchers.Default) {
            q.updateEvent(at, detail, id).also { com.berkeozkul.babylog.sync.SyncKick.kick() }
        }

    suspend fun lastEventOfType(type: String): Event? = withContext(Dispatchers.Default) {
        q.lastEventOfType(activeBabyId.value, type).executeAsOneOrNull()
    }

    /** En son kaka içeren bez kaydı (kabızlık takibi için). */
    suspend fun lastPoop(): Event? = withContext(Dispatchers.Default) {
        q.eventsOfType(activeBabyId.value, "DIAPER", 100).executeAsList().firstOrNull {
            it.detail?.contains("Kaka") == true || it.detail?.contains("Karışık") == true
        }
    }

    fun growth(): Flow<List<Growth>> =
        activeBabyId.flatMapLatest { q.allGrowth(it).asFlow().mapToList(Dispatchers.Default) }

    suspend fun addGrowth(heightCm: Double?, weightKg: Double?, date: kotlinx.datetime.LocalDate = today(), headCm: Double? = null, place: String? = null) = withContext(Dispatchers.Default) {
        val id = db.transactionWithResult {
            q.insertGrowth(activeBabyId.value, date.toString(), heightCm, weightKg, headCm, place)
            q.lastInsertId().executeAsOne()
        }
        val parts = listOfNotNull(heightCm?.let { "${fmt1(it)} cm" }, weightKg?.let { "${fmt1(it)} kg" }, headCm?.let { "baş ${fmt1(it)} cm" })
        RecordBus.emit(RecordBus.Rec(id, "GROWTH", parts.joinToString(" · ")))
    }

    private fun fmt1(v: Double) = ((v * 10).toLong() / 10.0).toString().replace('.', ',').removeSuffix(",0")

    suspend fun updateGrowth(id: Long, date: String, heightCm: Double?, weightKg: Double?, headCm: Double?, place: String?) = withContext(Dispatchers.Default) {
        q.updateGrowth(date, heightCm, weightKg, headCm, place, id)
    }

    suspend fun deleteGrowth(id: Long) = withContext(Dispatchers.Default) {
        q.deleteGrowth(id)
    }

    suspend fun eventsSince(sinceIso: String): List<Event> = withContext(Dispatchers.Default) {
        q.eventsSince(activeBabyId.value, sinceIso).executeAsList()
    }

    suspend fun latestGrowth(): Growth? = withContext(Dispatchers.Default) {
        q.allGrowth(activeBabyId.value).executeAsList().lastOrNull()
    }

    suspend fun getSetting(key: String): String? = withContext(Dispatchers.Default) {
        q.getSetting(key).executeAsOneOrNull()
    }

    suspend fun setSetting(key: String, value: String) = withContext(Dispatchers.Default) {
        q.setSetting(key, value)
        if (!key.startsWith("sync_")) com.berkeozkul.babylog.sync.SyncKick.kick()
    }

    private val blobKnown = mutableSetOf<String>()
    private val blobAbsent = mutableSetOf<String>()

    /** Eşitleme fotoğraf deposu (bulut özetine göre, yalnızca bu cihazda). */
    suspend fun blobGet(hash: String): String? = withContext(Dispatchers.Default) {
        if (hash in blobAbsent) return@withContext null
        val dir = q.getSetting(BLOB_DIR).executeAsOneOrNull()
        dir?.let { driverFactory.readPhotoBase64("$it/blob-$hash.jpg") }
            ?.also { blobKnown += hash } ?: null.also { blobAbsent += hash }
    }

    suspend fun blobHas(hash: String): Boolean = hash in blobKnown || blobGet(hash) != null

    suspend fun blobPut(hash: String, b64: String) = withContext(Dispatchers.Default) {
        if (hash in blobKnown) return@withContext
        driverFactory.writePhotoBase64("blob-$hash.jpg", b64)?.let { path ->
            val dir = path.substringBeforeLast('/')
            if (q.getSetting(BLOB_DIR).executeAsOneOrNull() != dir) q.setSetting(BLOB_DIR, dir)
            blobKnown += hash; blobAbsent -= hash
        }
    }

    /** Anahtarı [prefix] ile başlayan ayarlar (ör. aile üyesi profilleri). */
    suspend fun settingsWithPrefix(prefix: String): Map<String, String> = withContext(Dispatchers.Default) {
        q.allSettingsRaw().executeAsList().filter { it.key.startsWith(prefix) }.associate { it.key to it.value_ }
    }

    fun careSince(sinceDate: String): Flow<List<CareDone>> =
        activeBabyId.flatMapLatest { q.careSince(it, sinceDate).asFlow().mapToList(Dispatchers.Default) }

    suspend fun setCare(itemKey: String, date: String, done: Boolean) =
        withContext(Dispatchers.Default) {
            if (done) q.setCare(itemKey, date, activeBabyId.value) else q.unsetCare(itemKey, date, activeBabyId.value)
            com.berkeozkul.babylog.sync.SyncKick.kick()
        }

    fun teeth(): Flow<List<ToothDone>> =
        activeBabyId.flatMapLatest { q.allTeeth(it).asFlow().mapToList(Dispatchers.Default) }

    suspend fun setTooth(toothKey: String, done: Boolean) = withContext(Dispatchers.Default) {
        if (done) q.markTooth(toothKey, today().toString(), activeBabyId.value) else q.unmarkTooth(toothKey, activeBabyId.value)
    }

    suspend fun setToothDate(toothKey: String, date: String) = withContext(Dispatchers.Default) {
        q.markTooth(toothKey, date, activeBabyId.value)
    }

    fun devDone(): Flow<List<DevDone>> =
        activeBabyId.flatMapLatest { q.allDev(it).asFlow().mapToList(Dispatchers.Default) }

    suspend fun setDev(itemKey: String, done: Boolean) = withContext(Dispatchers.Default) {
        if (done) q.markDev(itemKey, today().toString(), activeBabyId.value) else q.unmarkDev(itemKey, activeBabyId.value)
    }

    suspend fun setDevDate(itemKey: String, date: String) = withContext(Dispatchers.Default) {
        q.markDev(itemKey, date, activeBabyId.value)
    }

    fun eventsOfType(type: String, limit: Long = 50): Flow<List<Event>> =
        activeBabyId.flatMapLatest { q.eventsOfType(it, type, limit).asFlow().mapToList(Dispatchers.Default) }

    fun milkBags(): Flow<List<MilkBag>> =
        q.allMilkBags().asFlow().mapToList(Dispatchers.Default)

    suspend fun addMilkBag(ml: Long, location: String) = withContext(Dispatchers.Default) {
        q.insertMilkBag(ml, today().toString(), location)
    }

    suspend fun addMilkBagAt(ml: Long, storedAt: String, location: String) = withContext(Dispatchers.Default) {
        q.insertMilkBag(ml, storedAt, location)
    }

    suspend fun restoreMilkBag(bag: MilkBag) = withContext(Dispatchers.Default) {
        q.insertMilkBagWithId(bag.id, bag.ml, bag.storedAt, bag.location)
    }

    suspend fun updateMilkBag(id: Long, ml: Long, location: String) = withContext(Dispatchers.Default) {
        q.updateMilkBag(ml, location, id)
    }

    /** Olayı ekler ve kimliğini döndürür. */
    suspend fun addEventReturningId(type: String, detail: String?): Long = withContext(Dispatchers.Default) {
        val author = q.getSetting("sync_display_name").executeAsOneOrNull()?.trim()?.ifEmpty { null }
        db.transactionWithResult {
            q.insertEvent(activeBabyId.value, type, (com.berkeozkul.babylog.ui.EventClock.consume() ?: now()).toString(), detail, author)
            q.lastInsertId().executeAsOne()
        }.also { id ->
            com.berkeozkul.babylog.sync.SyncKick.kick()
            RecordBus.emit(RecordBus.Rec(id, type, detail))
        }
    }

    suspend fun deleteMilkBag(id: Long) = withContext(Dispatchers.Default) {
        q.deleteMilkBag(id)
    }

    fun doctorItems(): Flow<List<DoctorItem>> =
        activeBabyId.flatMapLatest { q.allDoctorItems(it).asFlow().mapToList(Dispatchers.Default) }

    suspend fun addDoctorItem(kind: String, text: String, date: String, meta: String? = null): Long =
        withContext(Dispatchers.Default) {
            q.transactionWithResult {
                q.insertDoctorItem(activeBabyId.value, kind, text, date, meta)
                q.lastInsertId().executeAsOne()
            }
        }

    suspend fun updateDoctorItem(id: Long, text: String, date: String, done: Boolean, meta: String?) =
        withContext(Dispatchers.Default) { q.updateDoctorItem(text, date, if (done) 1L else 0L, meta, id) }

    suspend fun setDoctorDone(id: Long, done: Boolean) = withContext(Dispatchers.Default) {
        q.setDoctorDone(if (done) 1L else 0L, id)
    }

    suspend fun deleteDoctorItem(id: Long) = withContext(Dispatchers.Default) {
        q.deleteDoctorItem(id)
    }

    fun milestones(): Flow<List<Milestone>> =
        activeBabyId.flatMapLatest { q.allMilestones(it).asFlow().mapToList(Dispatchers.Default) }

    suspend fun addMilestone(title: String, date: String, note: String?, photoPath: String?) =
        withContext(Dispatchers.Default) {
            val id = db.transactionWithResult {
                q.insertMilestone(activeBabyId.value, title, date, note, photoPath)
                q.lastInsertId().executeAsOne()
            }
            RecordBus.emit(RecordBus.Rec(id, "FIRST", title))
        }

    suspend fun updateMilestone(id: Long, title: String, date: String, note: String?, photoPath: String?) = withContext(Dispatchers.Default) {
        q.updateMilestone(title, date, note, photoPath, id)
    }

    suspend fun deleteMilestone(id: Long) = withContext(Dispatchers.Default) {
        q.deleteMilestone(id)
    }

    fun vaccinesDone(): Flow<List<VaccineDone>> =
        activeBabyId.flatMapLatest { q.allVaccinesDone(it).asFlow().mapToList(Dispatchers.Default) }

    suspend fun setVaccineDate(key: String, date: String) = withContext(Dispatchers.Default) {
        RecordBus.emit(RecordBus.Rec(-1, "VACCINE_DONE", null, key))
        q.markVaccine(key, date, activeBabyId.value)
    }

    suspend fun setVaccineDone(key: String, done: Boolean) = withContext(Dispatchers.Default) {
        if (done) q.markVaccine(key, today().toString(), activeBabyId.value)
        else q.unmarkVaccine(key, activeBabyId.value)
        if (done) RecordBus.emit(RecordBus.Rec(-1, "VACCINE_DONE", null, key))
    }

    // ---------------------------------------------------------------- Yedekleme

    /** Bebek fotoğrafı ayarları içe aktarıldıkça artar; avatarlar yeniden yüklenir. */
    val photosVersion = kotlinx.coroutines.flow.MutableStateFlow(0)

    suspend fun exportJson(): String = withContext(Dispatchers.Default) {
        val data = BackupData(
            version = 3,
            exportedAt = now().toString(),
            babies = q.allBabiesRaw().executeAsList()
                .map { BabyDto(it.id, it.name, it.birthDate, it.gender) },
            events = q.allEventsRaw().executeAsList()
                .map { EventDto(it.id, it.babyId, it.type, it.at, it.detail, it.author) },
            growth = q.allGrowthRaw().executeAsList()
                .map { GrowthDto(it.id, it.babyId, it.date, it.heightCm, it.weightKg, it.headCm, it.place) },
            vaccines = q.allVaccinesRaw().executeAsList()
                .map { KeyDateDto(it.vaccineKey, it.doneDate, it.babyId) },
            settings = q.allSettingsRaw().executeAsList()
                .map { KeyValueDto(it.key, it.value_) }
                .map { kv ->
                    // Bebek profil fotoğrafı yalnızca bu cihazdaki dosya yolu olarak saklanır; aile/yedek için içeriği gömülür.
                    if (kv.key.startsWith(BABY_PHOTO_KEY) && kv.value.isNotBlank() && !kv.value.startsWith(PHOTO_DATA))
                        driverFactory.readPhotoBase64(com.berkeozkul.babylog.photo.resolvePhotoPath(kv.value))
                            ?.let { KeyValueDto(kv.key, PHOTO_DATA + it) } ?: kv
                    else kv
                },
            milestones = embedMilestonePhotos(
                q.allMilestonesRaw().executeAsList()
                    .map { MilestoneDto(it.id, it.babyId, it.title, it.date, it.note, it.photoPath) },
                driverFactory::readPhotoBase64,
            ),
            care = q.allCareRaw().executeAsList()
                .map { KeyDateDto(it.itemKey, it.date, it.babyId) },
            teeth = q.allTeethRaw().executeAsList()
                .map { KeyDateDto(it.toothKey, it.date, it.babyId) },
            dev = q.allDevRaw().executeAsList()
                .map { KeyDateDto(it.itemKey, it.date, it.babyId) },
            milkBags = q.allMilkBags().executeAsList()
                .map { MilkBagDto(it.id, it.ml, it.storedAt, it.location) },
            doctorItems = q.allDoctorRaw().executeAsList()
                .map { DoctorItemDto(it.id, it.babyId, it.kind, it.text, it.date, it.done, it.meta) },
        )
        Json { encodeDefaults = true }.encodeToString(BackupData.serializer(), data)
    }

    /** Yedeği mevcut kayıtlarla birleştirir; cihazdaki veriyi silmez. */
    /** Bebek kayıtlarını siler, ayarlara dokunmaz (aileye katılırken yerel veriyi aile verisiyle değiştirmek için). */
    /** Anne bölümü kayıtlarını bu cihazdan siler (anne bölümü başka bir telefonda gizlendiğinde). */
    suspend fun deleteMomData() = withContext(Dispatchers.Default) { db.transaction { q.deleteMomData(); q.deleteMomCare() } }

    suspend fun wipeRecords() = withContext(Dispatchers.Default) {
        db.transaction {
            q.wipeEvent(); q.wipeGrowth(); q.wipeVaccine(); q.wipeMilestone(); q.wipeCare()
            q.wipeTooth(); q.wipeDev(); q.wipeMilk(); q.wipeDoctor(); q.wipeBaby()
        }
    }

    /** Deletes every record on this device (babies, events, settings, photos' references...). */
    suspend fun wipeAll() = withContext(Dispatchers.Default) {
        db.transaction {
            q.wipeEvent(); q.wipeGrowth(); q.wipeVaccine(); q.wipeMilestone(); q.wipeCare()
            q.wipeTooth(); q.wipeDev(); q.wipeMilk(); q.wipeDoctor(); q.wipeSetting(); q.wipeBaby()
        }
        activeBabyId.value = 0L
    }

    /**
     * [replace]: kayıt tabloları (ayarlar hariç) aynı işlemde boşaltılıp gelen veriyle doldurulur.
     * Aile eşitlemesinde gereklidir: aksi halde başka telefonda silinen kayıtlar burada kalır ve geri gönderilir.
     */
    suspend fun importJson(json: String, replace: Boolean = false): Result<Int> = withContext(Dispatchers.Default) {
        runCatching {
            val data = Json { ignoreUnknownKeys = true }
                .decodeFromString(BackupData.serializer(), json)
            db.transaction {
                if (replace) {
                    q.wipeEvent(); q.wipeGrowth(); q.wipeVaccine(); q.wipeMilestone(); q.wipeCare()
                    q.wipeTooth(); q.wipeDev(); q.wipeMilk(); q.wipeDoctor(); q.wipeBaby()
                }
                data.babies.forEach { q.insertBabyWithId(it.id, it.name, it.birthDate, it.gender) }
                val fallbackBabyId = data.babies.firstOrNull()?.id ?: 0L
                data.events.forEach { q.insertEventWithId(it.id, it.babyId.takeIf { id -> id != 0L } ?: fallbackBabyId, it.type, it.at, it.detail, it.author) }
                data.growth.forEach { q.insertGrowthWithId(it.id, it.babyId.takeIf { id -> id != 0L } ?: fallbackBabyId, it.date, it.heightCm, it.weightKg, it.headCm, it.place) }
                data.vaccines.forEach { q.markVaccine(it.key, it.date, it.babyId.takeIf { id -> id != 0L } ?: fallbackBabyId) }
                data.settings.forEach { kv ->
                    val value = if (kv.key.startsWith(BABY_PHOTO_KEY) && kv.value.startsWith(PHOTO_DATA)) {
                        val b64 = kv.value.removePrefix(PHOTO_DATA)
                        val name = "baby-${kv.key.removePrefix(BABY_PHOTO_KEY)}-${b64.hashCode().toUInt()}.jpg"
                        val current = q.getSetting(kv.key).executeAsOneOrNull()
                        if (current != null && current.endsWith(name)) current
                        else driverFactory.writePhotoBase64(name, b64) ?: current.orEmpty()
                    } else kv.value
                    q.setSetting(kv.key, value)
                }
                restoreMilestonePhotos(data.milestones, driverFactory::writePhotoBase64).forEach {
                    q.insertMilestoneWithId(it.id, it.babyId.takeIf { id -> id != 0L } ?: fallbackBabyId, it.title, it.date, it.note, it.photoPath)
                }
                data.care.forEach { q.setCare(it.key, it.date, it.babyId.takeIf { id -> id != 0L } ?: fallbackBabyId) }
                data.teeth.forEach { q.markTooth(it.key, it.date, it.babyId.takeIf { id -> id != 0L } ?: fallbackBabyId) }
                data.dev.forEach { q.markDev(it.key, it.date, it.babyId.takeIf { id -> id != 0L } ?: fallbackBabyId) }
                data.milkBags.forEach { q.insertMilkBagWithId(it.id, it.ml, it.storedAt, it.location) }
                data.doctorItems.forEach {
                    q.insertDoctorItemWithId(it.id, it.babyId.takeIf { id -> id != 0L } ?: fallbackBabyId, it.kind, it.text, it.date, it.done, it.meta)
                }
            }
            photosVersion.value++
            activeBabyId.value = q.getSetting("active_baby_id").executeAsOneOrNull()?.toLongOrNull()
                ?: data.babies.firstOrNull()?.id
                ?: 0L
            data.events.size + data.growth.size + data.milestones.size
        }
    }

    companion object {
        fun now(): LocalDateTime =
            Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())

        fun today(): LocalDate = now().date
    }
}

private const val BABY_PHOTO_KEY = "baby_photo_"
private const val PHOTO_DATA = "data:"
private const val BLOB_DIR = "sync_blob_dir"
