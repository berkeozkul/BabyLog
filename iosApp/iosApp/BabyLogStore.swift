import Foundation
import SwiftUI
import WidgetKit
import ComposeApp

final class BabyLogStore: ObservableObject {
    /// Uygulama ve arka plan eşitlemesi aynı nesneyi kullanır.
    static let shared = BabyLogStore()
    @Published var state: IOSAppState?
    @Published var error: String?
    @Published var showSplash = true
    @Published var pendingQuickAction: String?
    private let controller = IOSAppController()

    init() {
        controller.observe { [weak self] value in DispatchQueue.main.async { self?.state = value; self?.updateWidget(value) } }
        DispatchQueue.main.asyncAfter(deadline: .now() + 3.2) { [weak self] in
            withAnimation(.easeOut(duration: 0.25)) { self?.showSplash = false }
        }
    }

    deinit { controller.stopObserving() }

    func saveBaby(name: String, birthDate: Date, gender: String? = nil) {
        controller.saveBaby(name: name, birthDate: birthDate.isoDay, gender: gender) { [weak self] error in Task { @MainActor in self?.error = error } }
    }

    func selectBaby(_ id: Int64) { controller.selectBaby(id: id) { [weak self] error in Task { @MainActor in self?.error = error } } }

    func addEvent(_ type: String, detail: String? = nil) {
        controller.addEvent(type: type, detail: detail) { [weak self] error in Task { @MainActor in self?.error = error } }
    }

    func deleteEvent(_ id: Int64) {
        controller.deleteEvent(id: id) { [weak self] error in Task { @MainActor in self?.error = error } }
    }

    func updateEvent(_ id: Int64, detail: String?) {
        controller.updateEvent(id: id, detail: detail) { [weak self] error in Task { @MainActor in self?.error = error } }
    }

    func addGrowth(height: Double?, weight: Double?) {
        controller.addGrowth(heightCm: height.map(KotlinDouble.init(value:)), weightKg: weight.map(KotlinDouble.init(value:))) { [weak self] error in Task { @MainActor in self?.error = error } }
    }
    func growthReference(metric: String, gender: String?, ageMonths: Double) -> IOSGrowthReference? {
        guard let gender else { return nil }
        return controller.growthReference(metric: metric, gender: gender, ageMonths: ageMonths)
    }
    func deleteGrowth(_ id: Int64) { controller.deleteGrowth(id: id) { [weak self] error in Task { @MainActor in self?.error = error } } }

    func setVaccine(_ key: String, done: Bool) {
        controller.setVaccineDone(key: key, done: done) { [weak self] error in Task { @MainActor in self?.error = error } }
    }

    func addDoctorItem(kind: String, text: String, date: Date = Date()) {
        controller.addDoctorItem(kind: kind, text: text, date: date.isoDay) { [weak self] error in Task { @MainActor in self?.error = error } }
    }

    func setDoctorItem(_ id: Int64, done: Bool) {
        controller.setDoctorDone(id: id, done: done) { [weak self] error in Task { @MainActor in self?.error = error } }
    }

    func deleteDoctorItem(_ id: Int64) {
        controller.deleteDoctorItem(id: id) { [weak self] error in Task { @MainActor in self?.error = error } }
    }

    func setCare(_ key: String, done: Bool) { controller.setCare(key: key, done: done) { [weak self] error in Task { @MainActor in self?.error = error } } }
    func setTooth(_ key: String, done: Bool) { controller.setTooth(key: key, done: done) { [weak self] error in Task { @MainActor in self?.error = error } } }
    func setDevelopment(_ key: String, done: Bool) { controller.setDevelopment(key: key, done: done) { [weak self] error in Task { @MainActor in self?.error = error } } }
    func addMilkBag(ml: Int64, location: String) { controller.addMilkBag(ml: ml, location: location) { [weak self] error in Task { @MainActor in self?.error = error } } }
    func deleteMilkBag(_ id: Int64) { controller.deleteMilkBag(id: id) { [weak self] error in Task { @MainActor in self?.error = error } } }
    func createDoctorReport(from: Date, to: Date, completion: @escaping (IOSDoctorReport?) -> Void) {
        controller.createDoctorReport(from: from.isoDay, to: to.isoDay) { [weak self] report, error in
            Task { @MainActor in self?.error = error; completion(report) }
        }
    }
    func exportBackup(completion: @escaping (String?) -> Void) { controller.exportBackup { [weak self] json, error in Task { @MainActor in self?.error = error; completion(json) } } }
    func importBackup(_ json: String, completion: @escaping (Int?) -> Void) { controller.importBackup(json: json) { [weak self] count, error in Task { @MainActor in self?.error = error; completion(count?.intValue) } } }
    func familyCode(completion: @escaping (String?) -> Void) { controller.familyCode { [weak self] code, error in Task { @MainActor in self?.error = error; completion(code) } } }
    func createFamily(url: String, key: String, completion: @escaping (String?) -> Void) { controller.createFamily(url: url, anonKey: key) { [weak self] code, error in Task { @MainActor in self?.error = error; completion(code) } } }
    func joinFamily(url: String, key: String, code: String, completion: @escaping (String?) -> Void) { controller.joinFamily(url: url, anonKey: key, code: code) { [weak self] familyCode, error in Task { @MainActor in self?.error = error; completion(familyCode) } } }
    func syncFamily(completion: @escaping (Bool) -> Void) { controller.syncFamily { [weak self] changed, error in Task { @MainActor in self?.error = error; completion(changed.boolValue) } } }
    func disconnectFamily(completion: @escaping () -> Void) { controller.disconnectFamily { [weak self] error in Task { @MainActor in self?.error = error; completion() } } }
    func addMilestone(title: String, date: Date, note: String?, photoPath: String?) { controller.addMilestone(title: title, date: date.isoDay, note: note, photoPath: photoPath) { [weak self] error in Task { @MainActor in self?.error = error } } }
    func deleteMilestone(_ id: Int64) { controller.deleteMilestone(id: id) { [weak self] error in Task { @MainActor in self?.error = error } } }
    func playNoise(_ type: String, minutes: Int32) { controller.playNoise(type: type, timerMinutes: minutes) }
    func stopNoise() { controller.stopNoise() }
    func assistantKey(completion: @escaping (String?) -> Void) { controller.assistantKey { [weak self] key, error in Task { @MainActor in self?.error = error; completion(key) } } }
    func saveAssistantKey(_ key: String, completion: @escaping () -> Void) { controller.saveAssistantKey(key: key) { [weak self] error in Task { @MainActor in self?.error = error; completion() } } }
    func askAssistant(_ question: String?, completion: @escaping (String?) -> Void) { controller.askAssistant(question: question) { [weak self] answer, error in Task { @MainActor in self?.error = error; completion(answer) } } }
    func handleDeepLink(_ url: URL) { guard url.scheme == "babylog", url.host == "add", let action = url.pathComponents.last else { return }; pendingQuickAction = action }
    private func updateWidget(_ value: IOSAppState) {
        // Widget ayrı bir süreçte çalışır; yalnızca ortak App Group'u okuyabilir.
        let defaults = UserDefaults(suiteName: "group.com.berkeozkul.babylog") ?? .standard
        let sleepWake = value.events.first { $0.type == "SLEEP" || $0.type == "WAKE" }
        if let s = sleepWake, s.type == "SLEEP", s.detail == nil { defaults.set("Uyuyor · \(s.at.timeOnly)'dan beri", forKey: "widget_status") }
        else if let w = sleepWake, w.type == "WAKE" { defaults.set("Uyanık · \(w.at.timeOnly)'dan beri", forKey: "widget_status") }
        else { defaults.set("", forKey: "widget_status") }
        // Kilit ekranı widget'ları: bugünkü toplam uyku ve son beslenme
        let sleepMin = value.events.filter { $0.type == "SLEEP" }.reduce(0) { $0 + Self.minutes($1.detail) }
        defaults.set(String(format: "%d:%02d", sleepMin / 60, sleepMin % 60), forKey: "widget_sleep_today")
        if let feed = value.events.first(where: { $0.type == "NURSE" || $0.type == "FEED" }) {
            let side = feed.type == "NURSE" ? (feed.detail?.components(separatedBy: "·").first?.trimmingCharacters(in: .whitespaces) ?? "") : "Mama"
            defaults.set(side, forKey: "widget_last_feed_side")
            defaults.set(Self.epoch(feed.at), forKey: "widget_last_feed_at")
            // Uyanık kartı: "Son beslenme 13:20 · 90 ml" (mamada ml, emzirmede taraf).
            let ml = feed.detail?.range(of: #"\d+\s*ml"#, options: .regularExpression).map { String(feed.detail![$0]) }
            defaults.set(feed.type == "FEED" ? (ml ?? "") : side, forKey: "widget_last_feed_detail")
        }
        defaults.set(value.baby?.name ?? "Bebeğiniz", forKey: "widget_baby_name")
        // Siri: bebek adlarıyla sorulabilsin ("Ela en son ne zaman beslendi").
        let names = value.babies.map { $0.name }.filter { !$0.isEmpty }
        if names != (defaults.stringArray(forKey: "widget_babies") ?? []) {
            defaults.set(names, forKey: "widget_babies")
            if #available(iOS 16.0, *) { BebekShortcuts.updateAppShortcutParameters() }
        }
        if let event = value.events.first { defaults.set(widgetTitle(event.type), forKey: "widget_last_record"); defaults.set(event.at.timeOnly, forKey: "widget_last_time") }
        else { defaults.set("", forKey: "widget_last_record"); defaults.set("", forKey: "widget_last_time") }  // boş: widget "—" / "İlk kaydı ekleyin"
        // Bugün özeti (gün şeridi): bugünkü kayıtlar "TÜR|saat" satırları.
        let today = Date().isoDay
        let todays = value.events.filter { $0.at.hasPrefix(today) }
        defaults.set(todays.map { "\($0.type)|\($0.at.timeOnly)" }.joined(separator: "\n"), forKey: "widget_day_events")
        // Süt stoğu
        defaults.set(value.milkBags.reduce(0) { $0 + Int($1.ml) }, forKey: "widget_milk_ml")
        defaults.set(value.milkBags.count, forKey: "widget_milk_bags")
        // Anı: en yeni ilk an
        if let m = value.milestones.max(by: { $0.date < $1.date }) {
            defaults.set(m.title, forKey: "widget_memory_title"); defaults.set(m.date, forKey: "widget_memory_date")
        } else { defaults.removeObject(forKey: "widget_memory_title") }
        // Aile akışı: başka bir aile üyesinin son 3 kaydı "kişi|tür|saat"
        let me = defaults.string(forKey: "widget_me")
        let family = value.events.filter { ($0.author ?? "").isEmpty == false && $0.author != me }.prefix(3)
        defaults.set(family.map { "\($0.author ?? "")|\(widgetTitle($0.type))|\($0.at.timeOnly)" }.joined(separator: "\n"), forKey: "widget_family")
        WidgetCenter.shared.reloadTimelines(ofKind: "BabyLogWidget")
        for k in ["BabyTodayWidget", "BabyQuickWidget", "BabyMemoryWidget", "BabyMilkWidget", "BabyFamilyWidget", "BabyEmergencyWidget"] { WidgetCenter.shared.reloadTimelines(ofKind: k) }
        WidgetCenter.shared.reloadTimelines(ofKind: "BabyLockWidget")
    }
    /// "1 sa 30 dk" / "45 dk" → dakika
    private static func minutes(_ detail: String?) -> Int {
        guard let d = detail else { return 0 }
        var total = 0
        if let r = d.range(of: #"(\d+(?:[.,]\d+)?)\s*sa"#, options: .regularExpression) {
            total += Int((Double(d[r].replacingOccurrences(of: "sa", with: "").replacingOccurrences(of: ",", with: ".").trimmingCharacters(in: .whitespaces)) ?? 0) * 60)
        }
        if let r = d.range(of: #"(\d+)\s*dk"#, options: .regularExpression) {
            total += Int(d[r].replacingOccurrences(of: "dk", with: "").trimmingCharacters(in: .whitespaces)) ?? 0
        }
        return total
    }
    /// "2026-12-05T14:32" (yerel saat) → epoch saniye
    private static func epoch(_ iso: String) -> Double {
        let f = DateFormatter(); f.locale = Locale(identifier: "en_US_POSIX"); f.timeZone = .current
        for fmt in ["yyyy-MM-dd'T'HH:mm:ss.SSS", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm"] {
            f.dateFormat = fmt
            if let d = f.date(from: iso) { return d.timeIntervalSince1970 }
        }
        return 0
    }
    private func widgetTitle(_ type: String) -> String { if type.contains("SLEEP") { return "Uyku" }; if type == "NURSE" { return "Emzirme" }; if type == "FEED" { return "Mama" }; if type == "DIAPER" { return "Bez" }; if type == "FOOD" { return "Ek gıda" }; if type == "WAKE" { return "Uyandı" }; return "Bakım kaydı" }
}

