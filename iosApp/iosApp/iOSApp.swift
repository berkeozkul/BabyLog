import SwiftUI
import ComposeApp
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
