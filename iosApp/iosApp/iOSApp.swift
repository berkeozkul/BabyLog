import SwiftUI
import ComposeApp
import AppIntents
#if canImport(ActivityKit)
import ActivityKit
#endif

@main
struct iOSApp: App {
    // Keeps widget data in sync with the shared database.
    @StateObject private var store = BabyLogStore()

    init() {
        if #available(iOS 16.2, *) { LiveActivityBridge.shared.host = BabyLiveActivityHost() }
    }

    var body: some Scene {
        WindowGroup {
            ZStack {
                Color(red: 0x3A / 255, green: 0x59 / 255, blue: 0x4A / 255).ignoresSafeArea()
                ComposeRootView().ignoresSafeArea(.all)
            }
                .onOpenURL { url in
                    store.handleDeepLink(url)
                    DeepLinks.shared.handle(urlOrAction: url.absoluteString)
                }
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
        var kind: String          // AWAKE | SLEEP | NURSE
        var start: Date
        var windowStart: String
        var windowEnd: String
        var side: String
        var windowFrom: Date?
        var windowTo: Date?
        var note: String?
        var pausedSeconds: Double?
    }
    var babyName: String
}

@available(iOS 16.2, *)
final class BabyLiveActivityHost: NSObject, LiveActivityHost {
    override init() {
        super.init()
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

    private var current: Activity<BabyActivityAttributes>? { Activity<BabyActivityAttributes>.activities.first }

    func update(kind: String, babyName: String, startEpochSeconds: Double, windowStart: String, windowEnd: String, side: String,
                windowFromSeconds: Double, windowToSeconds: Double, note: String, pausedSeconds: Double) {
        guard ActivityAuthorizationInfo().areActivitiesEnabled else { return }
        let state = BabyActivityAttributes.ContentState(
            kind: kind, start: Date(timeIntervalSince1970: startEpochSeconds),
            windowStart: windowStart, windowEnd: windowEnd, side: side,
            windowFrom: windowFromSeconds > 0 ? Date(timeIntervalSince1970: windowFromSeconds) : nil,
            windowTo: windowToSeconds > 0 ? Date(timeIntervalSince1970: windowToSeconds) : nil,
            note: note.isEmpty ? nil : note,
            pausedSeconds: pausedSeconds >= 0 ? pausedSeconds : nil)
        let content = ActivityContent(state: state, staleDate: nil)
        Task {
            if let a = current, a.attributes.babyName == babyName {
                await a.update(content)
            } else {
                for a in Activity<BabyActivityAttributes>.activities { await a.end(nil, dismissalPolicy: .immediate) }
                _ = try? Activity.request(attributes: BabyActivityAttributes(babyName: babyName), content: content, pushType: .token)
            }
        }
    }

    func end() {
        Task { for a in Activity<BabyActivityAttributes>.activities { await a.end(nil, dismissalPolicy: .immediate) } }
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

@available(iOS 16.0, *)
struct BebekShortcuts: AppShortcutsProvider {
    static var appShortcuts: [AppShortcut] {
        AppShortcut(intent: VoiceNurseLeftIntent(), phrases: ["\(.applicationName)'te sol emzirme başladı", "\(.applicationName) sol emzirme"], shortTitle: "Sol emzirme başladı", systemImageName: "drop")
        AppShortcut(intent: VoiceNurseEndIntent(), phrases: ["\(.applicationName)'te emzirme bitti", "\(.applicationName) emzirme bitti"], shortTitle: "Emzirme bitti", systemImageName: "drop.fill")
        AppShortcut(intent: VoiceSleepIntent(), phrases: ["\(.applicationName)'te bebek uyudu", "\(.applicationName) uyudu"], shortTitle: "Bebek uyudu", systemImageName: "moon")
        AppShortcut(intent: VoiceWakeIntent(), phrases: ["\(.applicationName)'te uyandı", "\(.applicationName) uyandı"], shortTitle: "Uyandı", systemImageName: "sun.max")
        AppShortcut(intent: VoiceDiaperWetIntent(), phrases: ["\(.applicationName)'te bez değişti ıslak", "\(.applicationName) ıslak bez"], shortTitle: "Bez değişti ıslak", systemImageName: "circle.bottomhalf.filled")
        AppShortcut(intent: VoiceDiaperDirtyIntent(), phrases: ["\(.applicationName)'te bez değişti kakalı", "\(.applicationName) kakalı bez"], shortTitle: "Bez değişti kakalı", systemImageName: "circle.bottomhalf.filled")
        AppShortcut(intent: VoiceFeedIntent(), phrases: ["\(.applicationName)'te mama", "\(.applicationName) mama verdim"], shortTitle: "Mama", systemImageName: "waterbottle")
    }
}
