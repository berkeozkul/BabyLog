package com.berkeozkul.babylog

import com.berkeozkul.babylog.data.DriverFactory
import com.berkeozkul.babylog.data.Repository
import com.berkeozkul.babylog.db.Event
import com.berkeozkul.babylog.db.Growth
import com.berkeozkul.babylog.model.VACCINE_SCHEDULE
import com.berkeozkul.babylog.model.CARE_ITEMS
import com.berkeozkul.babylog.model.DEV_ITEMS
import com.berkeozkul.babylog.model.TEETH
import com.berkeozkul.babylog.model.EPDS_QUESTIONS
import com.berkeozkul.babylog.model.GrowthMetric
import com.berkeozkul.babylog.model.Sex
import com.berkeozkul.babylog.model.whoBand
import com.berkeozkul.babylog.model.whoMedian
import com.berkeozkul.babylog.report.buildDoctorReportText
import com.berkeozkul.babylog.ai.GeminiClient
import com.berkeozkul.babylog.ai.buildAdvicePrompt
import com.berkeozkul.babylog.sound.NoisePlayer
import com.berkeozkul.babylog.sound.NoiseType
import com.berkeozkul.babylog.sync.FamilySyncController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus

data class IOSBaby(val id: Long, val name: String, val birthDate: String, val gender: String?)

data class IOSEvent(
    val id: Long,
    val type: String,
    val at: String,
    val detail: String?,
    val author: String? = null,
)

data class IOSGrowth(
    val id: Long,
    val date: String,
    val heightCm: Double?,
    val weightKg: Double?,
)

data class IOSVaccine(
    val key: String,
    val name: String,
    val monthDue: Int,
    val doneDate: String?,
)

data class IOSDoctorItem(
    val id: Long,
    val kind: String,
    val text: String,
    val date: String,
    val done: Boolean,
)

data class IOSCareItem(val key: String, val emoji: String, val name: String, val doneDates: List<String>)
data class IOSTooth(val key: String, val name: String, val upper: Boolean, val position: Int, val doneDate: String?)
data class IOSDevItem(val key: String, val text: String, val monthFrom: Int, val monthTo: Int, val doneDate: String?)
data class IOSDoctorReport(val csv: String, val html: String)
data class IOSMilkBag(val id: Long, val ml: Long, val storedAt: String, val location: String)
data class IOSEpdsOption(val label: String, val score: Int)
data class IOSEpdsQuestion(val text: String, val options: List<IOSEpdsOption>)
data class IOSGrowthReference(val median: Double, val low: Double, val high: Double)
data class IOSMilestone(val id: Long, val title: String, val date: String, val note: String?, val photoPath: String?)

private data class IOSCareMilkAndMemories(
    val care: List<com.berkeozkul.babylog.db.CareDone>,
    val milk: List<com.berkeozkul.babylog.db.MilkBag>,
    val milestones: List<com.berkeozkul.babylog.db.Milestone>,
)

private data class IOSHealthState(
    val vaccines: List<IOSVaccine>,
    val doctorItems: List<IOSDoctorItem>,
    val careItems: List<IOSCareItem>,
    val teeth: List<IOSTooth>,
    val development: List<IOSDevItem>,
    val milkBags: List<IOSMilkBag>,
    val milestones: List<IOSMilestone>,
)

data class IOSAppState(
    val baby: IOSBaby?,
    val babies: List<IOSBaby>,
    val events: List<IOSEvent>,
    val growth: List<IOSGrowth>,
    val vaccines: List<IOSVaccine>,
    val doctorItems: List<IOSDoctorItem>,
    val careItems: List<IOSCareItem>,
    val teeth: List<IOSTooth>,
    val development: List<IOSDevItem>,
    val milkBags: List<IOSMilkBag>,
    val milestones: List<IOSMilestone>,
    val epdsQuestions: List<IOSEpdsQuestion>,
)

/** SwiftUI'nin KMP veri katmanına bağlandığı küçük, platforma uygun sınır. */
class IOSAppController {
    private val repository = Repository(DriverFactory())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val noisePlayer = NoisePlayer()
    private var observation: Job? = null

    fun observe(onChange: (IOSAppState) -> Unit) {
        observation?.cancel()
        observation = scope.launch {
            val health = combine(
                repository.vaccinesDone(),
                repository.doctorItems(),
                combine(repository.careSince(Repository.today().toString()), repository.milkBags(), repository.milestones()) { care, milk, milestones ->
                    IOSCareMilkAndMemories(care, milk, milestones)
                },
                repository.teeth(),
                repository.devDone(),
            ) { vaccineDone, doctorItems, careAndMilk, teethDone, devDone ->
                val vaccineDates = vaccineDone.associate { it.vaccineKey to it.doneDate }
                val toothDates = teethDone.associate { it.toothKey to it.date }
                val devDates = devDone.associate { it.itemKey to it.date }
                IOSHealthState(
                    vaccines = VACCINE_SCHEDULE.map { IOSVaccine(it.key, it.name, it.monthDue, vaccineDates[it.key]) },
                    doctorItems = doctorItems.map { IOSDoctorItem(it.id, it.kind, it.text, it.date, it.done == 1L) },
                    careItems = CARE_ITEMS.map { item -> IOSCareItem(item.key, item.emoji, item.name, careAndMilk.care.filter { it.itemKey == item.key }.map { it.date }) },
                    teeth = TEETH.map { IOSTooth(it.key, it.name, it.upper, it.position, toothDates[it.key]) },
                    development = DEV_ITEMS.map { IOSDevItem(it.key, it.text, it.monthFrom, it.monthTo, devDates[it.key]) },
                    milkBags = careAndMilk.milk.map { IOSMilkBag(it.id, it.ml, it.storedAt, it.location) },
                    milestones = careAndMilk.milestones.map { IOSMilestone(it.id, it.title, it.date, it.note, it.photoPath) },
                )
            }
            val babies = combine(repository.baby(), repository.babies()) { active, all -> active to all }
            combine(
                babies,
                repository.eventsForDay(Repository.today()),
                repository.growth(),
                health,
            ) { babyState, events, growth, healthState ->
                val (baby, allBabies) = babyState
                IOSAppState(
                    baby = baby?.let { IOSBaby(it.id, it.name, it.birthDate, it.gender) },
                    babies = allBabies.map { IOSBaby(it.id, it.name, it.birthDate, it.gender) },
                    events = events.map(Event::toIOS),
                    growth = growth.map(Growth::toIOS),
                    vaccines = healthState.vaccines,
                    doctorItems = healthState.doctorItems,
                    careItems = healthState.careItems,
                    teeth = healthState.teeth,
                    development = healthState.development,
                    milkBags = healthState.milkBags,
                    milestones = healthState.milestones,
                    epdsQuestions = EPDS_QUESTIONS.map { question -> IOSEpdsQuestion(question.text, question.options.map { IOSEpdsOption(it.label, it.score) }) },
                )
            }.collect(onChange)
        }
    }

    fun stopObserving() {
        observation?.cancel()
        observation = null
    }

    fun selectBaby(id: Long, completion: (String?) -> Unit) = scope.launch {
        runCatching { repository.selectBaby(id) }.fold({ completion(null) }, { completion(it.message ?: "Bebek seçilemedi") })
    }

    fun growthReference(metric: String, gender: String, ageMonths: Double): IOSGrowthReference? {
        val growthMetric = if (metric == "weight") GrowthMetric.WEIGHT else if (metric == "height") GrowthMetric.HEIGHT else return null
        val sex = if (gender == "BOY") Sex.BOY else if (gender == "GIRL") Sex.GIRL else return null
        val band = whoBand(growthMetric, sex, ageMonths.toFloat())
        return IOSGrowthReference(whoMedian(growthMetric, sex, ageMonths.toFloat()).toDouble(), band.first.toDouble(), band.second.toDouble())
    }

    fun saveBaby(name: String, birthDate: String, gender: String?, completion: (String?) -> Unit) = launch(completion) {
        repository.saveBaby(name.trim(), birthDate, gender)
        repository.setSetting("onboarding_completed", "true")
    }

    fun addEvent(type: String, detail: String?, completion: (String?) -> Unit) = launch(completion) {
        repository.addEvent(type, detail)
    }

    fun deleteEvent(id: Long, completion: (String?) -> Unit) = launch(completion) {
        repository.deleteEvent(id)
    }

    fun updateEvent(id: Long, detail: String?, completion: (String?) -> Unit) = launch(completion) {
        repository.updateEventDetail(id, detail)
    }

    fun addGrowth(heightCm: Double?, weightKg: Double?, completion: (String?) -> Unit) = launch(completion) {
        repository.addGrowth(heightCm, weightKg)
    }

    fun deleteGrowth(id: Long, completion: (String?) -> Unit) = launch(completion) {
        repository.deleteGrowth(id)
    }

    fun setVaccineDone(key: String, done: Boolean, completion: (String?) -> Unit) = launch(completion) {
        repository.setVaccineDone(key, done)
    }

    fun addDoctorItem(kind: String, text: String, date: String, completion: (String?) -> Unit) = launch(completion) {
        repository.addDoctorItem(kind, text.trim(), date)
    }

    fun setDoctorDone(id: Long, done: Boolean, completion: (String?) -> Unit) = launch(completion) {
        repository.setDoctorDone(id, done)
    }

    fun deleteDoctorItem(id: Long, completion: (String?) -> Unit) = launch(completion) {
        repository.deleteDoctorItem(id)
    }

    fun setCare(key: String, done: Boolean, completion: (String?) -> Unit) = launch(completion) {
        repository.setCare(key, Repository.today().toString(), done)
    }

    fun setTooth(key: String, done: Boolean, completion: (String?) -> Unit) = launch(completion) {
        repository.setTooth(key, done)
    }

    fun setDevelopment(key: String, done: Boolean, completion: (String?) -> Unit) = launch(completion) {
        repository.setDev(key, done)
    }

    fun createDoctorReport(from: String, to: String, completion: (IOSDoctorReport?, String?) -> Unit) {
        scope.launch {
            runCatching {
                val baby = repository.baby().first()
                val events = repository.eventsSince("${from}T00:00").filter { it.at <= "${to}T23:59:59" }
                buildDoctorReportText(baby?.name ?: "Bebek", from, to, events)
            }.fold(
                onSuccess = { completion(IOSDoctorReport(it.csv, it.printableHtml), null) },
                onFailure = { completion(null, it.message ?: it.toString()) },
            )
        }
    }

    fun addMilkBag(ml: Long, location: String, completion: (String?) -> Unit) = launch(completion) {
        repository.addMilkBag(ml, location)
    }

    fun deleteMilkBag(id: Long, completion: (String?) -> Unit) = launch(completion) {
        repository.deleteMilkBag(id)
    }

    fun addMilestone(title: String, date: String, note: String?, photoPath: String?, completion: (String?) -> Unit) = launch(completion) {
        repository.addMilestone(title.trim(), date, note?.trim()?.takeIf { it.isNotEmpty() }, photoPath)
    }

    fun deleteMilestone(id: Long, completion: (String?) -> Unit) = launch(completion) {
        repository.deleteMilestone(id)
    }

    fun playNoise(type: String, timerMinutes: Int) {
        val noise = runCatching { NoiseType.valueOf(type) }.getOrDefault(NoiseType.WHITE)
        noisePlayer.play(com.berkeozkul.babylog.sound.SoundMix(listOf(noise)).also { com.berkeozkul.babylog.sound.SoundEngine.mix = it; com.berkeozkul.babylog.sound.SoundEngine.endsAt = 0L }, timerMinutes * 60_000L)
    }

    fun stopNoise() = noisePlayer.stop()

    fun assistantKey(completion: (String?, String?) -> Unit) {
        scope.launch {
            runCatching { repository.getSetting("gemini_api_key")?.takeIf { it.isNotBlank() } }
                .fold({ completion(it, null) }, { completion(null, it.message ?: it.toString()) })
        }
    }

    fun saveAssistantKey(key: String, completion: (String?) -> Unit) = launch(completion) {
        repository.setSetting("gemini_api_key", key.trim())
    }

    fun askAssistant(question: String?, completion: (String?, String?) -> Unit) {
        scope.launch {
            runCatching {
                val key = repository.getSetting("gemini_api_key")?.takeIf { it.isNotBlank() }
                    ?: error("Önce Gemini API anahtarını kaydedin.")
                val baby = repository.baby().first() ?: error("Bebek profili bulunamadı.")
                val today = Repository.today()
                val events = repository.eventsSince(today.minus(7, DateTimeUnit.DAY).toString())
                val prompt = buildAdvicePrompt(baby, today, events, repository.latestGrowth(), question?.trim()?.takeIf { it.isNotEmpty() })
                GeminiClient(key).generate(prompt)
            }.fold({ completion(it, null) }, { completion(null, it.message ?: it.toString()) })
        }
    }

    fun exportBackup(completion: (String?, String?) -> Unit) {
        scope.launch {
            runCatching { repository.exportJson() }
                .fold(onSuccess = { completion(it, null) }, onFailure = { completion(null, it.message ?: it.toString()) })
        }
    }

    fun importBackup(json: String, completion: (Int?, String?) -> Unit) {
        scope.launch {
            repository.importJson(json).fold(
                onSuccess = { completion(it, null) },
                onFailure = { completion(null, it.message ?: it.toString()) },
            )
        }
    }

    fun familyCode(completion: (String?, String?) -> Unit) {
        scope.launch { runCatching { FamilySyncController(repository).familyCode()?.takeIf { it.isNotBlank() } }.fold({ completion(it, null) }, { completion(null, it.message) }) }
    }

    fun createFamily(url: String, anonKey: String, completion: (String?, String?) -> Unit) {
        scope.launch { runCatching { FamilySyncController(repository).createFamily(url, anonKey) }.fold({ completion(it, null) }, { completion(null, it.message ?: it.toString()) }) }
    }

    fun joinFamily(url: String, anonKey: String, code: String, completion: (String?, String?) -> Unit) {
        scope.launch { runCatching { FamilySyncController(repository).joinFamily(url, anonKey, code) }.fold({ completion(it, null) }, { completion(null, it.message ?: it.toString()) }) }
    }

    fun syncFamily(completion: (Boolean, String?) -> Unit) {
        scope.launch { runCatching { FamilySyncController(repository).syncOnce() }.fold({ completion(it, null) }, { completion(false, it.message ?: it.toString()) }) }
    }

    fun disconnectFamily(completion: (String?) -> Unit) = launch(completion) {
        FamilySyncController(repository).disconnect()
    }

    private fun launch(completion: (String?) -> Unit, block: suspend () -> Unit) {
        scope.launch {
            runCatching { block() }
                .fold(onSuccess = { completion(null) }, onFailure = { completion(it.message ?: it.toString()) })
        }
    }
}

private fun Event.toIOS() = IOSEvent(id, type, at, detail, author)
private fun Growth.toIOS() = IOSGrowth(id, date, heightCm, weightKg)
