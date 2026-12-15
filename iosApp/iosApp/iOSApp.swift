import SwiftUI
import ComposeApp
import AppIntents
import BackgroundTasks
#if canImport(ActivityKit)
import ActivityKit
import WidgetKit
#endif

@main
struct iOSApp: App {
    // Keeps widget data in sync with the shared database.
    @StateObject private var store = BabyLogStore.shared
    @Environment(\.scenePhase) private var scenePhase
    @UIApplicationDelegateAdaptor(SilentPushDelegate.self) private var pushDelegate

    init() {
        if #available(iOS 16.2, *) { LiveActivityBridge.shared.host = BabyLiveActivityHost() }
        BackgroundSync.register()
    }

    var body: some Scene {
        WindowGroup {
            ZStack {
                Color(red: 0xF7 / 255, green: 0xF5 / 255, blue: 0xF0 / 255).ignoresSafeArea()
                ComposeRootView().ignoresSafeArea(.all)
            }
                .onOpenURL { url in
                    store.handleDeepLink(url)
                    DeepLinks.shared.handle(urlOrAction: url.absoluteString)
                }
        }
        .onChange(of: scenePhase) { phase in
            if phase == .background { BackgroundSync.schedule() }
        }
    }
}

/// Hosts the shared Compose UI so iOS and Android show identical screens.
struct ComposeRootView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        let vc = MainViewControllerKt.MainViewController()
        vc.view.backgroundColor = UIColor(red: 0x3A / 255, green: 0x59 / 255, blue: 0x4A / 255, alpha: 1)
        return vc
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

// MARK: - Live Activity (kilit ekranı + Dynamic Island)
// Bu yapı BabyLogWidget.swift içindekiyle birebir aynı olmalı.
@available(iOS 16.1, *)
struct BabyActivityAttributes: ActivityAttributes {
    public struct ContentState: Codable, Hashable {
        var kind: String          // AWAKE | SLEEP | NURSE | PUMP
        var start: Date
        var windowStart: String
        var windowEnd: String
        var side: String
        var windowFrom: Date?
        var windowTo: Date?
        var note: String?
        var pausedSeconds: Double?
        /// Süt sağma hedef süresi (sn).
        var targetSeconds: Double? = nil
        /// Kayıt bitti özeti; doluysa 5 sn gösterilip kapanır.
        var summary: String? = nil
        /// Ana satırın bebeği (etkinlik birden fazla bebeği taşıyabilir).
        var name: String? = nil
        /// Aynı anda süren diğer bebeklerin kayıtları.
        var rows: [LiveRow]? = nil
    }
    struct LiveRow: Codable, Hashable {
        var name: String
        var kind: String
        var start: Date
        var pausedSeconds: Double?
    }
    var babyName: String
}

@available(iOS 16.2, *)
final class BabyLiveActivityHost: NSObject, LiveActivityHost {
    override init() {
        super.init()
        // Aksan değişince: widget timeline'ları ve açık Live Activity yeniden çizilsin.
        NotificationCenter.default.addObserver(forName: Notification.Name("BabyLogAccentChanged"), object: nil, queue: .main) { _ in
            WidgetCenter.shared.reloadAllTimelines()
            Task {
                for a in Activity<BabyActivityAttributes>.activities where a.activityState == .active {
                    await a.update(ActivityContent(state: a.content.state, staleDate: nil))
                }
            }
        }
        // Ailedeki diğer telefonlar bu adreslerle kilit ekranı kartını uzaktan başlatır / günceller.
        if #available(iOS 17.2, *) {
            Task {
                for await data in Activity<BabyActivityAttributes>.pushToStartTokenUpdates {
                    LivePush.shared.onToken(kind: "start", token: data.map { String(format: "%02x", $0) }.joined())
                }
            }
        }
        for a in Activity<BabyActivityAttributes>.activities { observe(a) }
        Task {
            for await a in Activity<BabyActivityAttributes>.activityUpdates { observe(a) }
        }
    }

    private func observe(_ activity: Activity<BabyActivityAttributes>) {
        Task {
            for await data in activity.pushTokenUpdates {
                LivePush.shared.onToken(kind: "activity", token: data.map { String(format: "%02x", $0) }.joined())
            }
        }
    }

    /// Sona ermemiş tek etkinlik (birden fazla bebek aynı kartta satır satır gösterilir).
    private var current: Activity<BabyActivityAttributes>? {
        Activity<BabyActivityAttributes>.activities.first { $0.activityState == .active || $0.activityState == .stale }
    }

    func update(kind: String, babyName: String, startEpochSeconds: Double, windowStart: String, windowEnd: String, side: String,
                windowFromSeconds: Double, windowToSeconds: Double, note: String, pausedSeconds: Double,
                targetSeconds: Double, summary: String, rows: String) {
        guard ActivityAuthorizationInfo().areActivitiesEnabled else { return }
        let parsedRows: [BabyActivityAttributes.LiveRow] = rows.isEmpty ? [] : rows.components(separatedBy: "\u{1E}").compactMap { line in
            let f = line.components(separatedBy: "\u{1F}")
            guard f.count == 4, let st = Double(f[2]) else { return nil }
            let p = Double(f[3]) ?? -1
            return .init(name: f[0], kind: f[1], start: Date(timeIntervalSince1970: st), pausedSeconds: p >= 0 ? p : nil)
        }
        let state = BabyActivityAttributes.ContentState(
            kind: kind, start: Date(timeIntervalSince1970: startEpochSeconds),
            windowStart: windowStart, windowEnd: windowEnd, side: side,
            windowFrom: windowFromSeconds > 0 ? Date(timeIntervalSince1970: windowFromSeconds) : nil,
            windowTo: windowToSeconds > 0 ? Date(timeIntervalSince1970: windowToSeconds) : nil,
            note: note.isEmpty ? nil : note,
            pausedSeconds: pausedSeconds >= 0 ? pausedSeconds : nil,
            targetSeconds: targetSeconds > 0 ? targetSeconds : nil,
            summary: summary.isEmpty ? nil : summary,
            name: babyName,
            rows: parsedRows.isEmpty ? nil : parsedRows)
        // Uyanık kartı: tahmini uyku saati gelince sistem kartı "bayat" sayar ve uyarı görünümüne geçer.
        let content = ActivityContent(state: state, staleDate: kind == "AWAKE" ? state.windowTo : nil)
        Task {
            if !summary.isEmpty {
                // Kayıt bitti: özet 5 sn kilit ekranında kalır, sonra kapanır ("Geri al" bu sürede çalışır).
                if let a = current { await a.end(content, dismissalPolicy: .after(Date().addingTimeInterval(5))) }
                return
            }
            if let a = current {
                await a.update(content)
            } else {
                _ = try? Activity.request(attributes: BabyActivityAttributes(babyName: babyName), content: content, pushType: .token)
            }
        }
    }

    func end() {
        Task { for a in Activity<BabyActivityAttributes>.activities { await a.end(nil, dismissalPolicy: .immediate) } }
    }
}

// MARK: - Kilit ekranı düğmeleri (uygulamayı açmadan)
/// Widget hedefindeki aynı adlı türle eşleşir; sistem bunu uygulamanın sürecinde, arka planda çalıştırır.
@available(iOS 17.0, *)
struct LiveActionIntent: LiveActivityIntent {
    static var title: LocalizedStringResource = "BabyLog işlemi"
    static var isDiscoverable: Bool = false
    @Parameter(title: "İşlem") var action: String
    init() {}
    init(action: String) { self.action = action }
    func perform() async throws -> some IntentResult {
        await withCheckedContinuation { (c: CheckedContinuation<Void, Never>) in
            DispatchQueue.main.async { MainViewControllerKt.performLiveAction(action: action) { c.resume() } }
        }
        return .result()
    }
}

// MARK: - Kontrol Merkezi uyku düğmesi (iOS 18) — widget hedefindeki aynı adlı türle eşleşir.
@available(iOS 18.0, *)
struct SleepToggleIntent: SetValueIntent, LiveActivityIntent {
    static var title: LocalizedStringResource = "Uyku başlat / bitir"
    static var isDiscoverable: Bool = false
    @Parameter(title: "Uyuyor") var value: Bool
    init() {}
    func perform() async throws -> some IntentResult {
        let action = value ? "sleep" : "wake"
        await withCheckedContinuation { (c: CheckedContinuation<Void, Never>) in
            DispatchQueue.main.async { MainViewControllerKt.performLiveAction(action: action) { c.resume() } }
        }
        return .result()
    }
}

// MARK: - Siri: "Son beslenme ne zaman?" (uygulamayı açmadan yanıt + küçük kart)
/// Siri'nin tanıdığı bebek adları (App Group'taki "widget_babies").
@available(iOS 16.0, *)
struct BabyEntity: AppEntity {
    static var typeDisplayRepresentation: TypeDisplayRepresentation = "Bebek"
    static var defaultQuery = BabyQuery()
    var id: String
    var displayRepresentation: DisplayRepresentation { DisplayRepresentation(title: "\(id)") }
}

@available(iOS 16.0, *)
struct BabyQuery: EntityQuery {
    private var names: [String] { (UserDefaults(suiteName: "group.com.berkeozkul.babylog") ?? .standard).stringArray(forKey: "widget_babies") ?? [] }
    func entities(for identifiers: [String]) async throws -> [BabyEntity] { names.filter { identifiers.contains($0) }.map { BabyEntity(id: $0) } }
    func suggestedEntities() async throws -> [BabyEntity] { names.map { BabyEntity(id: $0) } }
}

@available(iOS 16.0, *)
struct LastFeedIntent: AppIntent {
    static var title: LocalizedStringResource = "Son beslenme ne zaman?"
    static var openAppWhenRun: Bool = false
    @Parameter(title: "Bebek") var baby: BabyEntity?
    func perform() async throws -> some IntentResult & ProvidesDialog & ShowsSnippetView {
        let d = UserDefaults(suiteName: "group.com.berkeozkul.babylog") ?? .standard
        let active = d.string(forKey: "widget_baby_name") ?? ""
        let who = baby?.id ?? active
        if let b = baby?.id, !active.isEmpty, b != active {
            // Widget verisi yalnızca uygulamada seçili bebeğe ait; yanlış bebeğin saatini söylemeyelim.
            return .result(dialog: "\(b) için kayıtları görmek üzere uygulamada \(b)'yı seçin.", view: LastFeedSnippet(date: nil, side: "", name: b))
        }
        let at = d.double(forKey: "widget_last_feed_at")
        let side = d.string(forKey: "widget_last_feed_side") ?? ""
        guard at > 0 else { return .result(dialog: "\(who) için henüz beslenme kaydı yok.", view: LastFeedSnippet(date: nil, side: "", name: who)) }
        let date = Date(timeIntervalSince1970: at)
        let mins = max(Int(Date().timeIntervalSince(date) / 60), 0)
        let ago = mins >= 60 ? "\(mins / 60) saat \(mins % 60) dakika" : "\(mins) dakika"
        let f = DateFormatter(); f.dateFormat = "HH:mm"
        let what = side.isEmpty ? "" : (side == "Mama" ? " (mama)" : " (\(side) taraf)")
        return .result(dialog: "\(who) en son \(ago) önce, \(f.string(from: date))'de beslendi\(what).", view: LastFeedSnippet(date: date, side: side, name: who))
    }
}

@available(iOS 16.0, *)
struct LastFeedSnippet: View {
    let date: Date?
    let side: String
    var name: String = ""
    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: "drop.fill").font(.title2).foregroundStyle(.tint)
            VStack(alignment: .leading, spacing: 2) {
                Text(name.isEmpty ? "Son beslenme" : "\(name) · son beslenme").font(.caption).foregroundStyle(.secondary)
                if let d = date {
                    (Text(d, style: .relative) + Text(" önce")).font(.title3.bold())
                    if !side.isEmpty { Text(side).font(.subheadline).foregroundStyle(.secondary) }
                } else {
                    Text("Kayıt yok").font(.title3.bold())
                }
            }
            Spacer()
        }
        .padding()
    }
}

// MARK: - Sesle kayıt (Siri / Kısayollar)
// Her komut uygulamayı açar ve eylemi Bugün ekranına iletir; ekranda onay ve "Geri al" görünür.
@available(iOS 16.0, *)
private func runVoice(_ action: String) async {
    await MainActor.run { DeepLinks.shared.handle(urlOrAction: action) }
}

@available(iOS 16.0, *)
struct VoiceNurseLeftIntent: AppIntent {
    static var title: LocalizedStringResource = "Sol emzirme başladı"
    static var openAppWhenRun: Bool = true
    func perform() async throws -> some IntentResult { await runVoice("voice_nurse_left"); return .result() }
}

@available(iOS 16.0, *)
struct VoiceNurseEndIntent: AppIntent {
    static var title: LocalizedStringResource = "Emzirme bitti"
    static var openAppWhenRun: Bool = true
    func perform() async throws -> some IntentResult { await runVoice("voice_nurse_end"); return .result() }
}

@available(iOS 16.0, *)
struct VoiceSleepIntent: AppIntent {
    static var title: LocalizedStringResource = "Bebek uyudu"
    static var openAppWhenRun: Bool = true
    func perform() async throws -> some IntentResult { await runVoice("voice_sleep"); return .result() }
}

@available(iOS 16.0, *)
struct VoiceWakeIntent: AppIntent {
    static var title: LocalizedStringResource = "Uyandı"
    static var openAppWhenRun: Bool = true
    func perform() async throws -> some IntentResult { await runVoice("voice_wake"); return .result() }
}

@available(iOS 16.0, *)
struct VoiceDiaperWetIntent: AppIntent {
    static var title: LocalizedStringResource = "Bez değişti ıslak"
    static var openAppWhenRun: Bool = true
    func perform() async throws -> some IntentResult { await runVoice("voice_diaper_wet"); return .result() }
}

@available(iOS 16.0, *)
struct VoiceDiaperDirtyIntent: AppIntent {
    static var title: LocalizedStringResource = "Bez değişti kakalı"
    static var openAppWhenRun: Bool = true
    func perform() async throws -> some IntentResult { await runVoice("voice_diaper_dirty"); return .result() }
}

@available(iOS 16.0, *)
struct VoiceFeedIntent: AppIntent {
    static var title: LocalizedStringResource = "Mama"
    static var openAppWhenRun: Bool = true
    @Parameter(title: "Miktar (ml)", requestValueDialog: "Kaç ml?")
    var ml: Int
    func perform() async throws -> some IntentResult { await runVoice("voice_feed_\(ml)"); return .result() }
}

/// Serbest cümle: "bebeğin bezini kaydet", "kaka yaptı", "120 ml mama"… Uygulama içindeki ayrıştırıcı anlamlandırır.
/// Kısayollar uygulamasında kendi cümlenizle (BabyLog demeden) bir kısayol oluşturup bu eylemi bağlayabilirsiniz.
@available(iOS 16.0, *)
struct VoiceTextIntent: AppIntent {
    static var title: LocalizedStringResource = "BabyLog'a kaydet"
    static var description = IntentDescription("Söylediğiniz cümleyi kayda çevirir: çiş, kaka, mama, emzirme, uyku, ateş, ilaç, not…")
    static var openAppWhenRun: Bool = true
    @Parameter(title: "Ne oldu?", requestValueDialog: "Ne kaydedeyim?")
    var text: String
    func perform() async throws -> some IntentResult { await runVoice("voice_text:\(text)"); return .result() }
}

/// Uygulamayı açıp mikrofonu başlatır.
@available(iOS 16.0, *)
struct VoiceListenIntent: AppIntent {
    static var title: LocalizedStringResource = "BabyLog dinlesin"
    static var openAppWhenRun: Bool = true
    func perform() async throws -> some IntentResult { await runVoice("listen"); return .result() }
}

@available(iOS 16.0, *)
struct VoicePeeIntent: AppIntent {
    static var title: LocalizedStringResource = "Çiş yaptı"
    static var openAppWhenRun: Bool = true
    func perform() async throws -> some IntentResult { await runVoice("voice_pee"); return .result() }
}

@available(iOS 16.0, *)
struct VoicePoopIntent: AppIntent {
    static var title: LocalizedStringResource = "Kaka yaptı"
    static var openAppWhenRun: Bool = true
    func perform() async throws -> some IntentResult { await runVoice("voice_poop"); return .result() }
}

@available(iOS 16.0, *)
struct VoiceNurseRightIntent: AppIntent {
    static var title: LocalizedStringResource = "Sağ emzirme başladı"
    static var openAppWhenRun: Bool = true
    func perform() async throws -> some IntentResult { await runVoice("voice_nurse_right"); return .result() }
}

@available(iOS 16.0, *)
struct BebekShortcuts: AppShortcutsProvider {
    static var appShortcuts: [AppShortcut] {
        AppShortcut(intent: VoiceNurseLeftIntent(), phrases: ["\(.applicationName)'te sol emzirme başladı", "\(.applicationName) sol emzirme"])
        AppShortcut(intent: VoiceNurseEndIntent(), phrases: ["\(.applicationName)'te emzirme bitti", "\(.applicationName) emzirme bitti"])
        AppShortcut(intent: VoiceSleepIntent(), phrases: ["\(.applicationName)'te bebek uyudu", "\(.applicationName) uyudu"])
        AppShortcut(intent: VoiceWakeIntent(), phrases: ["\(.applicationName)'te uyandı", "\(.applicationName) uyandı"])
        AppShortcut(intent: VoiceListenIntent(), phrases: ["\(.applicationName) dinle", "\(.applicationName)'e kaydet", "\(.applicationName) kaydet"])
        AppShortcut(intent: VoicePeeIntent(), phrases: ["\(.applicationName)'te çiş", "\(.applicationName) çiş yaptı", "\(.applicationName) bez değişti ıslak"])
        AppShortcut(intent: VoicePoopIntent(), phrases: ["\(.applicationName)'te kaka", "\(.applicationName) kaka yaptı", "\(.applicationName) bez değişti kakalı"])
        AppShortcut(intent: VoiceNurseRightIntent(), phrases: ["\(.applicationName)'te sağ emzirme başladı", "\(.applicationName) sağ emzirme"])
        AppShortcut(intent: VoiceFeedIntent(), phrases: ["\(.applicationName)'te mama", "\(.applicationName) mama verdim"])
        AppShortcut(intent: LastFeedIntent(), phrases: [
            "\(.applicationName) \(\.$baby) ne zaman beslendi",
            "\(.applicationName) \(\.$baby) en son ne zaman yedi",
            "\(\.$baby) en son ne zaman beslendi \(.applicationName)",
            "\(.applicationName) son beslenme ne zaman",
        ])
    }
}


/// Sessiz push: ailede biri kayıt yapınca sunucu bu telefona görünmez bir bildirim yollar,
/// iOS uygulamayı arka planda kısa süre uyandırır ve aile verisi çekilir (widget'lar da tazelenir).
final class SilentPushDelegate: NSObject, UIApplicationDelegate {
    func application(_ application: UIApplication, didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        application.registerForRemoteNotifications()
        return true
    }

    func application(_ application: UIApplication, didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
        LivePush.shared.onToken(kind: "device", token: deviceToken.map { String(format: "%02x", $0) }.joined())
    }

    func application(_ application: UIApplication, didFailToRegisterForRemoteNotificationsWithError error: Error) {}

    func application(_ application: UIApplication, didReceiveRemoteNotification userInfo: [AnyHashable: Any],
                     fetchCompletionHandler completionHandler: @escaping (UIBackgroundFetchResult) -> Void) {
        guard (userInfo["bl_sync"] as? Int) == 1 || (userInfo["bl_sync"] as? Bool) == true else { completionHandler(.noData); return }
        var done = false
        let finish: (UIBackgroundFetchResult) -> Void = { r in
            DispatchQueue.main.async { guard !done else { return }; done = true; completionHandler(r) }
        }
        // iOS ~30 sn verir; güvenli tarafta kal.
        DispatchQueue.main.asyncAfter(deadline: .now() + 25) { finish(.failed) }
        DispatchQueue.main.async {
            BabyLogStore.shared.syncFamily { _ in
                DispatchQueue.main.asyncAfter(deadline: .now() + 2) {
                    WidgetCenter.shared.reloadAllTimelines()
                    finish(.newData)
                }
            }
        }
    }
}

/// Uygulama kapalıyken aile verisini eşitler; değişen kayıtlar widget'a yansır.
/// iOS çalıştırma zamanını kendisi belirler (pil, kullanım alışkanlığı); 15 dakikadan önce istenmez.
enum BackgroundSync {
    static let id = "com.berkeozkul.babylog.sync"

    static func register() {
        BGTaskScheduler.shared.register(forTaskWithIdentifier: id, using: nil) { task in
            guard let refresh = task as? BGAppRefreshTask else { task.setTaskCompleted(success: false); return }
            handle(refresh)
        }
    }

    static func schedule() {
        let request = BGAppRefreshTaskRequest(identifier: id)
        request.earliestBeginDate = Date(timeIntervalSinceNow: 15 * 60)
        try? BGTaskScheduler.shared.submit(request)
    }

    private static func handle(_ task: BGAppRefreshTask) {
        schedule()
        var finished = false
        let finish: (Bool) -> Void = { ok in
            DispatchQueue.main.async {
                guard !finished else { return }
                finished = true
                task.setTaskCompleted(success: ok)
            }
        }
        task.expirationHandler = { finish(false) }
        DispatchQueue.main.async {
            BabyLogStore.shared.syncFamily { _ in
                // Veritabanı değişikliği gözlemciye ve widget'a ulaşsın diye kısa bekle.
                DispatchQueue.main.asyncAfter(deadline: .now() + 2) { finish(true) }
            }
        }
    }
}
