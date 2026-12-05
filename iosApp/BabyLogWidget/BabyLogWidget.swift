import WidgetKit
import SwiftUI
import ActivityKit

struct BabyLogEntry: TimelineEntry {
    let date: Date
    let babyName: String
    let lastRecord: String
    let lastTime: String
    var status: String = ""
}

struct BabyLogProvider: TimelineProvider {
    func placeholder(in context: Context) -> BabyLogEntry { .init(date: Date(), babyName: "Bebeğiniz", lastRecord: "Henüz kayıt yok", lastTime: "") }
    func getSnapshot(in context: Context, completion: @escaping (BabyLogEntry) -> Void) { completion(entry()) }
    func getTimeline(in context: Context, completion: @escaping (Timeline<BabyLogEntry>) -> Void) {
        completion(Timeline(entries: [entry()], policy: .after(Date().addingTimeInterval(15 * 60))))
    }
    private func entry() -> BabyLogEntry {
        let defaults = UserDefaults(suiteName: "group.com.berkeozkul.babylog") ?? .standard
        return .init(date: Date(), babyName: defaults.string(forKey: "widget_baby_name") ?? "Bebeğiniz", lastRecord: defaults.string(forKey: "widget_last_record") ?? "Henüz kayıt yok", lastTime: defaults.string(forKey: "widget_last_time") ?? "", status: defaults.string(forKey: "widget_status") ?? "")
    }
}

struct BabyLogWidgetView: View {
    @Environment(\.widgetFamily) private var family
    let entry: BabyLogEntry
    private let green = Color(red: 46/255, green: 111/255, blue: 104/255)
    private let cream = Color(red: 247/255, green: 245/255, blue: 240/255)
    var body: some View {
        VStack(alignment: .leading, spacing: family == .systemSmall ? 8 : 12) {
            HStack { Image(systemName: "moon.stars.fill").foregroundStyle(green); Text(entry.babyName).font(.headline); Spacer() }
            if !entry.status.isEmpty { Text(entry.status).font(.caption.weight(.semibold)).foregroundStyle(green).lineLimit(1) }
            VStack(alignment: .leading, spacing: 3) { Text("SON KAYIT").font(.caption2.bold()).foregroundStyle(.secondary); Text(entry.lastRecord).font(.title3.weight(.semibold)).lineLimit(2); if !entry.lastTime.isEmpty { Text(entry.lastTime).font(.caption.monospacedDigit()).foregroundStyle(.secondary) } }
            Spacer(minLength: 0)
            if family != .systemSmall {
                HStack(spacing: 8) { WidgetAction(title: "Beslenme", icon: "heart.fill", url: "babylog://add/nurse"); WidgetAction(title: "Bez", icon: "figure.child", url: "babylog://add/diaper"); WidgetAction(title: "Uyku", icon: "moon.fill", url: "babylog://add/sleep") }
            } else { Link(destination: URL(string: "babylog://add/nurse")!) { Label("Kayıt ekle", systemImage: "plus.circle.fill").font(.caption.bold()).foregroundStyle(green) } }
        }.padding(16).containerBackground(cream, for: .widget)
    }
}

private struct WidgetAction: View {
    let title: String, icon: String, url: String
    var body: some View { Link(destination: URL(string: url)!) { VStack(spacing: 4) { Image(systemName: icon); Text(title).font(.caption2.bold()) }.frame(maxWidth: .infinity).padding(.vertical, 8).background(Color.white.opacity(0.7)).clipShape(RoundedRectangle(cornerRadius: 10)) } }
}

struct BabyLogWidget: Widget {
    let kind = "BabyLogWidget"
    var body: some WidgetConfiguration { StaticConfiguration(kind: kind, provider: BabyLogProvider()) { BabyLogWidgetView(entry: $0) }.configurationDisplayName("BabyLog").description("Son bakım kaydını görün ve hızlıca yeni kayıt ekleyin.").supportedFamilies([.systemSmall, .systemMedium]) }
}

@main
struct BabyLogWidgetBundle: WidgetBundle { var body: some Widget { BabyLogWidget(); BabyLiveActivity() } }

// MARK: - Live Activity (kilit ekranı + Dynamic Island)
// iosApp/iOSApp.swift içindekiyle birebir aynı olmalı.
struct BabyActivityAttributes: ActivityAttributes {
    public struct ContentState: Codable, Hashable {
        var kind: String
        var start: Date
        var windowStart: String
        var windowEnd: String
        var side: String
    }
    var babyName: String
}

private let liveGreen = Color(red: 46/255, green: 111/255, blue: 104/255)
private let liveSleep = Color(red: 0x6B/255, green: 0x7F/255, blue: 0xB8/255)
private let liveNurse = Color(red: 0xC9/255, green: 0x7B/255, blue: 0x84/255)

private extension BabyActivityAttributes.ContentState {
    var title: String { kind == "SLEEP" ? "Uyuyor" : kind == "NURSE" ? "Emziriyor" : "Uyanık" }
    var icon: String { kind == "SLEEP" ? "moon.fill" : kind == "NURSE" ? "heart.fill" : "sun.max.fill" }
    var tint: Color { kind == "SLEEP" ? liveSleep : kind == "NURSE" ? liveNurse : liveGreen }
    var subtitle: String {
        switch kind {
        case "AWAKE": return windowStart.isEmpty ? "" : "Uyku penceresi \(windowStart) – \(windowEnd)"
        case "NURSE": return side.isEmpty ? "" : "\(side) taraf"
        default: return "Uyku sürüyor"
        }
    }
    var actionTitle: String { kind == "SLEEP" ? "Uyandı" : kind == "NURSE" ? "Bitir" : "Uyudu" }
    var actionURL: URL { URL(string: kind == "SLEEP" ? "babylog://live/wake" : kind == "NURSE" ? "babylog://live/nurse_end" : "babylog://live/sleep")! }
}

private struct LiveActionButton: View {
    let state: BabyActivityAttributes.ContentState
    var body: some View {
        Link(destination: state.actionURL) {
            Text(state.actionTitle).font(.subheadline.bold()).foregroundStyle(.white)
                .padding(.horizontal, 16).padding(.vertical, 8)
                .background(state.tint, in: Capsule())
        }
    }
}

struct BabyLiveActivity: Widget {
    var body: some WidgetConfiguration {
        ActivityConfiguration(for: BabyActivityAttributes.self) { ctx in
            let s = ctx.state
            HStack(spacing: 12) {
                Image(systemName: s.icon).font(.title2).foregroundStyle(s.tint)
                    .frame(width: 44, height: 44).background(s.tint.opacity(0.15), in: Circle())
                VStack(alignment: .leading, spacing: 2) {
                    Text("\(ctx.attributes.babyName) · \(s.title)").font(.subheadline.weight(.semibold))
                    Text(timerInterval: s.start...Date.distantFuture, countsDown: false)
                        .font(.title2.monospacedDigit().bold()).foregroundStyle(s.tint)
                    if !s.subtitle.isEmpty { Text(s.subtitle).font(.caption).foregroundStyle(.secondary) }
                }
                Spacer()
                LiveActionButton(state: s)
            }
            .padding(16)
            .activityBackgroundTint(Color(red: 247/255, green: 245/255, blue: 240/255))
            .activitySystemActionForegroundColor(liveGreen)
        } dynamicIsland: { ctx in
            let s = ctx.state
            return DynamicIsland {
                DynamicIslandExpandedRegion(.leading) {
                    Label(s.title, systemImage: s.icon).font(.subheadline.bold()).foregroundStyle(s.tint)
                }
                DynamicIslandExpandedRegion(.trailing) {
                    Text(timerInterval: s.start...Date.distantFuture, countsDown: false)
                        .font(.title3.monospacedDigit().bold()).multilineTextAlignment(.trailing).frame(maxWidth: 90)
                }
                DynamicIslandExpandedRegion(.bottom) {
                    HStack {
                        VStack(alignment: .leading) {
                            Text(ctx.attributes.babyName).font(.caption.bold())
                            if !s.subtitle.isEmpty { Text(s.subtitle).font(.caption2).foregroundStyle(.secondary) }
                        }
                        Spacer()
                        LiveActionButton(state: s)
                    }
                }
            } compactLeading: {
                Image(systemName: s.icon).foregroundStyle(s.tint)
            } compactTrailing: {
                Text(timerInterval: s.start...Date.distantFuture, countsDown: false)
                    .monospacedDigit().frame(maxWidth: 48).foregroundStyle(s.tint)
            } minimal: {
                Image(systemName: s.icon).foregroundStyle(s.tint)
            }
            .widgetURL(URL(string: "babylog://open"))
        }
    }
}
