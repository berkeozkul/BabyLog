import WidgetKit
import SwiftUI

struct BabyLogEntry: TimelineEntry {
    let date: Date
    let babyName: String
    let lastRecord: String
    let lastTime: String
}

struct BabyLogProvider: TimelineProvider {
    func placeholder(in context: Context) -> BabyLogEntry { .init(date: Date(), babyName: "Bebeğiniz", lastRecord: "Henüz kayıt yok", lastTime: "") }
    func getSnapshot(in context: Context, completion: @escaping (BabyLogEntry) -> Void) { completion(entry()) }
    func getTimeline(in context: Context, completion: @escaping (Timeline<BabyLogEntry>) -> Void) {
        completion(Timeline(entries: [entry()], policy: .after(Date().addingTimeInterval(15 * 60))))
    }
    private func entry() -> BabyLogEntry {
        let defaults = UserDefaults.standard
        return .init(date: Date(), babyName: defaults.string(forKey: "widget_baby_name") ?? "Bebeğiniz", lastRecord: defaults.string(forKey: "widget_last_record") ?? "Henüz kayıt yok", lastTime: defaults.string(forKey: "widget_last_time") ?? "")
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
struct BabyLogWidgetBundle: WidgetBundle { var body: some Widget { BabyLogWidget() } }
