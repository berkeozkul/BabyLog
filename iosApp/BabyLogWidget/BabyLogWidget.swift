import WidgetKit
import SwiftUI
import ActivityKit
import AppIntents

/// Kilit ekranı düğmeleri: uygulamayı açmadan çalışır. Aynı adlı tür uygulama hedefinde de tanımlı;
/// LiveActivityIntent sistem tarafından uygulamanın sürecinde çalıştırılır (buradaki perform kullanılmaz).
struct LiveActionIntent: LiveActivityIntent {
    static var title: LocalizedStringResource = "BabyLog işlemi"
    static var isDiscoverable: Bool = false
    @Parameter(title: "İşlem") var action: String
    init() {}
    init(action: String) { self.action = action }
    func perform() async throws -> some IntentResult { .result() }
}

private let backgroundActions: Set<String> = ["nurse_pause", "nurse_left", "nurse_right", "nurse_end", "wake", "sleep", "live_undo"]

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
        return .init(date: Date(), babyName: defaults.string(forKey: "widget_baby_name") ?? "Bebeğiniz", lastRecord: defaults.string(forKey: "widget_last_record") ?? "", lastTime: defaults.string(forKey: "widget_last_time") ?? "", status: defaults.string(forKey: "widget_status") ?? "")
    }
}

struct BabyLogWidgetView: View {
    @Environment(\.widgetFamily) private var family
    @Environment(\.colorScheme) private var scheme
    let entry: BabyLogEntry
    // Uygulamadaki açık / koyu renkler: yazı rengi arka planla birlikte değişir, böylece her modda okunur.
    private var dark: Bool { scheme == .dark }
    private var bg: Color { dark ? Color(hex: 0x0B0F10) : Color(hex: 0xF7F5F0) }
    private var ink: Color { dark ? Color(hex: 0xE7ECE8) : Color(hex: 0x202522) }
    private var muted: Color { dark ? Color(hex: 0xA9B3AD) : Color(hex: 0x5D655F) }
    private var accent: Color { dark ? Color(hex: 0x79B7AD) : Color(hex: 0x2E6F68) }
    private var tile: Color { dark ? Color(hex: 0x192122) : Color(hex: 0xFFFCF7) }
    private var line: Color { dark ? Color(hex: 0x34403D) : Color(hex: 0xD8DCD5) }
    var body: some View {
        VStack(alignment: .leading, spacing: family == .systemSmall ? 6 : 10) {
            HStack(spacing: 6) {
                Image(systemName: "moon.stars.fill").foregroundStyle(accent)
                Text(entry.babyName).font(.headline).foregroundStyle(ink).lineLimit(1)
                Spacer(minLength: 0)
            }
            if !entry.status.isEmpty { Text(entry.status).font(.caption.weight(.semibold)).foregroundStyle(accent).lineLimit(1) }
            if entry.lastRecord.isEmpty {
                // Boş durum: hiç kayıt yok
                VStack(alignment: .leading, spacing: 2) {
                    Text("—").font(.title2.weight(.semibold)).foregroundStyle(ink)
                    Text("İlk kaydı ekleyin").font(.caption.weight(.semibold)).foregroundStyle(accent)
                }
            } else {
            VStack(alignment: .leading, spacing: 2) {
                Text("SON KAYIT").font(.caption2.bold()).foregroundStyle(muted)
                Text(entry.lastRecord).font(family == .systemSmall ? .headline : .title3.weight(.semibold)).foregroundStyle(ink).lineLimit(2).minimumScaleFactor(0.8)
                if !entry.lastTime.isEmpty { Text(entry.lastTime).font(.caption.monospacedDigit()).foregroundStyle(muted) }
            }
            }
            Spacer(minLength: 0)
            if family != .systemSmall {
                HStack(spacing: 8) {
                    WidgetAction(title: "Beslenme", icon: "heart.fill", url: "babylog://add/nurse", ink: ink, fill: tile, line: line)
                    WidgetAction(title: "Bez", icon: "figure.child", url: "babylog://add/diaper", ink: ink, fill: tile, line: line)
                    WidgetAction(title: "Uyku", icon: "moon.fill", url: "babylog://add/sleep", ink: ink, fill: tile, line: line)
                    WidgetAction(title: "Sesle", icon: "mic.fill", url: "babylog://add/listen", ink: ink, fill: tile, line: line)
                }
            } else {
                Link(destination: URL(string: "babylog://add/nurse")!) { Label("Kayıt ekle", systemImage: "plus.circle.fill").font(.caption.bold()).foregroundStyle(accent) }
            }
        }
        .containerBackground(bg, for: .widget)
        .widgetURL(entry.lastRecord.isEmpty ? URL(string: "babylog://add/quick") : nil)
    }
}

private struct WidgetAction: View {
    let title: String, icon: String, url: String
    let ink: Color, fill: Color, line: Color
    var body: some View {
        Link(destination: URL(string: url)!) {
            VStack(spacing: 4) { Image(systemName: icon); Text(title).font(.caption2.bold()).lineLimit(1) }
                .foregroundStyle(ink)
                .frame(maxWidth: .infinity).padding(.vertical, 8)
                .background(fill, in: RoundedRectangle(cornerRadius: 10))
                .overlay(RoundedRectangle(cornerRadius: 10).stroke(line, lineWidth: 1))
        }
    }
}

struct BabyLogWidget: Widget {
    let kind = "BabyLogWidget"
    var body: some WidgetConfiguration { StaticConfiguration(kind: kind, provider: BabyLogProvider()) { BabyLogWidgetView(entry: $0) }.configurationDisplayName("BabyLog").description("Son bakım kaydını görün ve hızlıca yeni kayıt ekleyin.").supportedFamilies([.systemSmall, .systemMedium]) }
}

@main
struct BabyLogWidgetBundle: WidgetBundle {
    var body: some Widget {
        BabyLogWidget(); BabyLockWidget(); BabyLiveActivity()
        BabyTodayWidget(); BabyQuickWidget(); BabyMemoryWidget(); BabyMilkWidget(); BabyFamilyWidget()
        if #available(iOSApplicationExtension 18.0, *) { SleepControl() }
    }
}

// MARK: - Kilit ekranı: saatin üstündeki widget'lar (tasarım: "gece emzirme + saatin üstünde widget'lar")
struct LockEntry: TimelineEntry {
    let date: Date
    let sleepToday: String      // "2:10"
    let lastFeedSide: String    // "Sağ"
    let lastFeedAt: Date?
}

struct LockProvider: TimelineProvider {
    func placeholder(in context: Context) -> LockEntry { .init(date: Date(), sleepToday: "2:10", lastFeedSide: "Sağ", lastFeedAt: Date().addingTimeInterval(-3900)) }
    func getSnapshot(in context: Context, completion: @escaping (LockEntry) -> Void) { completion(entry()) }
    func getTimeline(in context: Context, completion: @escaping (Timeline<LockEntry>) -> Void) {
        completion(Timeline(entries: [entry()], policy: .after(Date().addingTimeInterval(15 * 60))))
    }
    private func entry() -> LockEntry {
        let d = UserDefaults(suiteName: "group.com.berkeozkul.babylog") ?? .standard
        let at = d.double(forKey: "widget_last_feed_at")
        return .init(date: Date(), sleepToday: d.string(forKey: "widget_sleep_today") ?? "0:00",
                     lastFeedSide: d.string(forKey: "widget_last_feed_side") ?? "",
                     lastFeedAt: at > 0 ? Date(timeIntervalSince1970: at) : nil)
    }
}

struct BabyLockWidgetView: View {
    @Environment(\.widgetFamily) private var family
    let entry: LockEntry
    var body: some View {
        switch family {
        case .accessoryCircular:
            ZStack {
                AccessoryWidgetBackground()
                VStack(spacing: 1) {
                    // Nini çizgisel varyantı (renk sisteme bırakılır: vibrant / accented).
                    Image(systemName: "bird").font(.system(size: 13, weight: .regular)).widgetAccentable()
                    Text(entry.lastFeedAt == nil && entry.sleepToday == "0:00" ? "—" : entry.sleepToday).font(.system(size: 14, weight: .bold)).monospacedDigit()
                }
            }
            .widgetURL(URL(string: entry.lastFeedAt == nil && entry.sleepToday == "0:00" ? "babylog://add/quick" : "babylog://open"))
            .containerBackground(.clear, for: .widget)
        default:
            VStack(alignment: .leading, spacing: 1) {
                Label("Son beslenme", systemImage: "bird").font(.system(size: 14, weight: .bold)).widgetAccentable()
                if let at = entry.lastFeedAt {
                    (Text(entry.lastFeedSide.isEmpty ? "" : "\(entry.lastFeedSide) · ") + Text(at, style: .relative) + Text(" önce"))
                        .font(.system(size: 13)).lineLimit(1)
                } else {
                    Text("— · İlk kaydı ekleyin").font(.system(size: 13))
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .widgetURL(URL(string: entry.lastFeedAt == nil ? "babylog://add/quick" : "babylog://add/nurse"))
            .containerBackground(.clear, for: .widget)
        }
    }
}

struct BabyLockWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "BabyLockWidget", provider: LockProvider()) { BabyLockWidgetView(entry: $0) }
            .configurationDisplayName("BabyLog · kilit ekranı")
            .description("Bugünkü uyku ve son beslenme.")
            .supportedFamilies([.accessoryCircular, .accessoryRectangular])
    }
}

// MARK: - Live Activity (kilit ekranı + Dynamic Island)
// iosApp/iOSApp.swift içindekiyle birebir aynı olmalı.
struct BabyActivityAttributes: ActivityAttributes {
    public struct ContentState: Codable, Hashable {
        var kind: String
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

private extension Color {
    init(hex: UInt32, alpha: Double = 1) {
        self.init(.sRGB, red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255, opacity: alpha)
    }
}
private let groupDefaults = UserDefaults(suiteName: "group.com.berkeozkul.babylog") ?? .standard
/// Kullanıcının uygulamada seçtiği aksan (Green / Blue / Pink), App Group'tan.
private var accentName: String { groupDefaults.string(forKey: "widget_accent") ?? "Green" }

/// Kilit ekranı kartı: aksanın primaryContainer zemini, onPrimaryContainer metin, primary ana düğme.
private enum LA {
    static var container: Color { switch accentName { case "Blue": return Color(hex: 0xD8E4EF); case "Pink": return Color(hex: 0xEDDDE5); default: return Color(hex: 0xD5E7E2) } }
    static var onContainer: Color { switch accentName { case "Blue": return Color(hex: 0x28384F); case "Pink": return Color(hex: 0x4A2D38); default: return Color(hex: 0x173F3B) } }
    static var accentPrimary: Color { switch accentName { case "Blue": return Color(hex: 0x496489); case "Pink": return Color(hex: 0x815264); default: return Color(hex: 0x2E6F68) } }
    /// Dynamic Island (siyah zemin) için aksanın açık tonu.
    static var islandLight: Color { switch accentName { case "Blue": return Color(hex: 0x8CACD2); case "Pink": return Color(hex: 0xCB98AC); default: return Color(hex: 0x79B7AD) } }
    static var ink: Color { onContainer }
    static var muted: Color { onContainer.opacity(0.7) }
    static var card: Color { container }
    static var brand: Color { accentPrimary }
    static var primary: Color { accentPrimary }
    static let onPrimary = Color.white
    // Dynamic Island metin renkleri (zemin sistem siyahı).
    static let islandInk = Color(hex: 0xE7ECE8)
    static let islandMuted = Color(hex: 0xA9B3AD)
    static var window: Color { accentPrimary }
    static var nurse: Color { accentPrimary }
    static var secondary: Color { onContainer.opacity(0.10) }
    static let pill = Color(hex: 0x1F2626)
}

private func hhmm(_ d: Date) -> String {
    let f = DateFormatter(); f.dateFormat = "HH:mm"; f.locale = Locale(identifier: "tr_TR"); return f.string(from: d)
}

private func kindWord(_ kind: String) -> String {
    switch kind { case "SLEEP": return "uyuyor"; case "NURSE": return "emzirme"; case "PUMP": return "süt sağma"; default: return "uyanık" }
}

private extension BabyActivityAttributes.ContentState {
    var statusWord: String { kindWord(kind) }
    var since: String { "\(hhmm(start))'\(kind == "SLEEP" ? "ten" : "den") beri" }
    var paused: Bool { pausedSeconds != nil }
    /// Emzirmede harf yerine taraf ikonu (emzirme_sol / emzirme_sag).
    var islandIcon: String {
        switch kind {
        case "SLEEP": return "moon"
        case "NURSE": return side == "Sağ" ? "circle.righthalf.filled" : "circle.lefthalf.filled"
        case "PUMP": return "drop.halffull"
        default: return "sun.max"
        }
    }
    var islandTint: Color { LA.islandLight }
    func who(_ fallback: String) -> String { name ?? fallback }
}

private struct AppBadge: View {
    var body: some View {
        RoundedRectangle(cornerRadius: 6).fill(LA.brand).frame(width: 22, height: 22)
            .overlay(Image(systemName: "moon.stars.fill").font(.system(size: 11, weight: .semibold)).foregroundStyle(Color.white))
    }
}

/// Büyük sayaç: duraklatılmışsa sabit, değilse canlı.
private struct ElapsedText: View {
    let state: BabyActivityAttributes.ContentState
    var body: some View {
        if let p = state.pausedSeconds {
            let m = Int(p) / 60
            Text(m >= 60 ? String(format: "%d:%02d:%02d", m / 60, m % 60, Int(p) % 60) : String(format: "%d:%02d", m, Int(p) % 60))
                .opacity(0.6)
        } else {
            Text(timerInterval: state.start...Date.distantFuture, countsDown: false)
        }
    }
}

/// İnce çubuk: geçen süre + uyku penceresi kutusu (tasarımdaki gibi).
private struct WindowBar: View {
    let state: BabyActivityAttributes.ContentState
    var body: some View {
        GeometryReader { g in
            let w = g.size.width
            let end = (state.windowTo ?? state.start.addingTimeInterval(3600))
            let total = max(end.timeIntervalSince(state.start) * 1.22, 60)
            let frac = { (d: Date) -> CGFloat in CGFloat(min(max(d.timeIntervalSince(state.start) / total, 0), 1)) }
            ZStack(alignment: .leading) {
                Capsule().fill(LA.ink.opacity(0.18)).frame(height: 4)
                ProgressView(timerInterval: state.start...state.start.addingTimeInterval(total), countsDown: false, label: { EmptyView() }, currentValueLabel: { EmptyView() })
                    .progressViewStyle(.linear).tint(LA.ink).frame(height: 4)
                if let from = state.windowFrom, let to = state.windowTo {
                    RoundedRectangle(cornerRadius: 3)
                        .fill(LA.window.opacity(0.22))
                        .overlay(RoundedRectangle(cornerRadius: 3).stroke(LA.window, lineWidth: 1.5))
                        .frame(width: max((frac(to) - frac(from)) * w, 6), height: 12)
                        .offset(x: frac(from) * w)
                }
            }
            .frame(height: 16)
        }
        .frame(height: 16)
    }
}

private struct ActionTile: View {
    let title: String, url: String, primary: Bool
    var radius: CGFloat = 12
    var height: CGFloat = 44
    var secondaryFill: Color = LA.secondary
    var ink: Color? = nil
    var body: some View {
        let action = url.components(separatedBy: "/").last ?? ""
        let label = Text(title).font(.system(size: 16, weight: .semibold))
            .foregroundStyle(primary ? LA.onPrimary : (ink ?? LA.ink))
            .frame(maxWidth: .infinity, minHeight: height)
            .background(primary ? LA.primary : secondaryFill, in: RoundedRectangle(cornerRadius: radius))
        if url.hasPrefix("babylog://live/"), backgroundActions.contains(action) {
            Button(intent: LiveActionIntent(action: action)) { label }.buttonStyle(.plain)
        } else {
            Link(destination: URL(string: url)!) { label }
        }
    }
}

/// Emzirme: iki taraf kutusu (aktif: beyaz zemin + primary çerçeve) ve son taraf bilgisi.
private struct NurseSides: View {
    let state: BabyActivityAttributes.ContentState
    var body: some View {
        let last = groupDefaults.string(forKey: "widget_last_feed_side") ?? ""
        VStack(alignment: .leading, spacing: 4) {
            HStack(spacing: 8) {
                ForEach(["Sol", "Sağ"], id: \.self) { side in
                    let active = side == state.side
                    Text(active ? "\(side) · aktif" : side)
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundStyle(active ? LA.primary : LA.ink)
                        .frame(maxWidth: .infinity, minHeight: 34)
                        .background(active ? Color.white : LA.secondary, in: RoundedRectangle(cornerRadius: 10))
                        .overlay(RoundedRectangle(cornerRadius: 10).stroke(active ? LA.primary : .clear, lineWidth: 1.5))
                }
            }
            if !last.isEmpty { Text("Son taraf: \(last)").font(.system(size: 12)).foregroundStyle(LA.muted) }
        }
    }
}

/// Uyku zaman çubuğu: başlangıç, son beslenme ve tahmini uyanış noktaları; şu anki konum ProgressView.
private struct SleepTimeline: View {
    let state: BabyActivityAttributes.ContentState
    var body: some View {
        let feedAt: Date? = { let t = groupDefaults.double(forKey: "widget_last_feed_at"); return t > 0 ? Date(timeIntervalSince1970: t) : nil }()
        let wake = state.windowTo ?? state.start.addingTimeInterval(90 * 60)
        let from = min(feedAt ?? state.start, state.start)
        let total = max(wake.timeIntervalSince(from), 60)
        VStack(spacing: 4) {
            GeometryReader { g in
                let w = g.size.width
                let x = { (d: Date) -> CGFloat in CGFloat(min(max(d.timeIntervalSince(from) / total, 0), 1)) * w }
                ZStack(alignment: .leading) {
                    ProgressView(timerInterval: from...wake, countsDown: false, label: { EmptyView() }, currentValueLabel: { EmptyView() })
                        .progressViewStyle(.linear).tint(LA.primary)
                    if let f = feedAt, f < state.start { Circle().fill(LA.muted).frame(width: 8, height: 8).offset(x: x(f) - 4) }
                    Circle().fill(LA.primary).frame(width: 10, height: 10).offset(x: x(state.start) - 5)
                    Circle().stroke(LA.primary, lineWidth: 2).frame(width: 10, height: 10).offset(x: w - 10)
                }
                .frame(height: 12)
            }
            .frame(height: 12)
            HStack {
                if let f = feedAt, f < state.start { Text("Beslenme \(hhmm(f))") }
                Text("Uyudu \(hhmm(state.start))")
                Spacer()
                Text("~\(hhmm(wake)) uyanış")
            }
            .font(.system(size: 12)).foregroundStyle(LA.muted).monospacedDigit()
        }
    }
}

/// Sağma: hedef süreye doğru dolan çubuk.
private struct TargetBar: View {
    let state: BabyActivityAttributes.ContentState
    var body: some View {
        let target = max(state.targetSeconds ?? 900, 60)
        ProgressView(timerInterval: state.start...state.start.addingTimeInterval(target), countsDown: false, label: { EmptyView() }, currentValueLabel: { EmptyView() })
            .progressViewStyle(.linear).tint(LA.nurse)
    }
}

/// Aynı anda süren diğer bebekler: ad · durum · süre.
private struct OtherRows: View {
    let rows: [BabyActivityAttributes.LiveRow]
    var island = false
    var body: some View {
        VStack(spacing: 6) {
            ForEach(rows, id: \.self) { r in
                HStack {
                    Text("\(r.name) · \(kindWord(r.kind))").font(.system(size: 14)).foregroundStyle(island ? LA.islandMuted : LA.muted)
                    Spacer()
                    Group {
                        if let p = r.pausedSeconds {
                            Text(String(format: "%d:%02d", Int(p) / 60, Int(p) % 60)).opacity(0.6)
                        } else {
                            Text(timerInterval: r.start...Date.distantFuture, countsDown: false)
                        }
                    }
                    .font(.system(size: 15, weight: .semibold)).monospacedDigit().foregroundStyle(island ? LA.islandLight : LA.ink)
                    .multilineTextAlignment(.trailing).frame(maxWidth: 80, alignment: .trailing)
                }
            }
        }
    }
}

/// Kayıt bitti: 5 sn özet + Geri al.
private struct SummaryCard: View {
    let name: String
    let s: BabyActivityAttributes.ContentState
    var body: some View {
        HStack(spacing: 10) {
            AppBadge()
            VStack(alignment: .leading, spacing: 2) {
                Text(name).font(.system(size: 13)).foregroundStyle(LA.muted)
                Text(s.summary ?? "").font(.system(size: 17, weight: .semibold)).foregroundStyle(LA.ink).lineLimit(2)
            }
            Spacer()
            ActionTile(title: "Geri al", url: "babylog://live/live_undo", primary: false, radius: 20, height: 40).frame(width: 96)
        }
        .padding(16)
    }
}

/// Kilit ekranındaki kart (tasarım ekran 1 ve 2).
private struct LockCard: View {
    let name: String
    let s: BabyActivityAttributes.ContentState
    var body: some View {
        if s.summary != nil {
            SummaryCard(name: name, s: s)
        } else {
            main
        }
    }

    private var main: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 8) {
                AppBadge()
                Text("\(name) · \(s.statusWord)").font(.system(size: 14)).foregroundStyle(LA.muted)
                Spacer()
                if s.kind == "NURSE" {
                    if let p = s.pausedSeconds {
                        Text("Duraklatıldı · \(Int(p) / 60) dk").font(.system(size: 14, weight: .semibold)).foregroundStyle(LA.muted)
                    } else {
                        HStack(spacing: 4) {
                            Image(systemName: s.islandIcon)
                            Text("\(s.side.uppercased(with: Locale(identifier: "tr_TR"))) aktif")
                        }
                        .font(.system(size: 14, weight: .semibold)).foregroundStyle(LA.nurse)
                    }
                } else if s.kind == "PUMP" {
                    Text(s.note ?? "").font(.system(size: 14, weight: .semibold)).foregroundStyle(LA.nurse)
                } else {
                    Text(s.since).font(.system(size: 14)).foregroundStyle(LA.muted)
                }
            }
            HStack(alignment: .bottom) {
                ElapsedText(state: s).font(.system(size: 34, weight: .semibold)).monospacedDigit().foregroundStyle(LA.ink)
                Spacer()
                if s.kind == "AWAKE", !s.windowStart.isEmpty {
                    VStack(alignment: .trailing, spacing: 0) {
                        Text("Uyku penceresi").font(.system(size: 13)).foregroundStyle(LA.muted)
                        Text("\(s.windowStart) – \(s.windowEnd)").font(.system(size: 17, weight: .bold)).monospacedDigit().foregroundStyle(LA.ink)
                    }
                } else if s.kind == "SLEEP", let n = s.note {
                    Text(n).font(.system(size: 15)).foregroundStyle(LA.muted)
                } else if s.kind == "NURSE" || s.kind == "PUMP" {
                    Text(s.since).font(.system(size: 15)).foregroundStyle(LA.muted)
                }
            }
            .padding(.top, 4)
            let hasRows = !(s.rows ?? []).isEmpty
            if hasRows {
                EmptyView()
            } else if s.kind == "PUMP" {
                TargetBar(state: s).padding(.top, 8)
            } else if s.kind == "SLEEP" {
                SleepTimeline(state: s).padding(.top, 8)
            } else if s.kind == "NURSE" {
                NurseSides(state: s).padding(.top, 8)
            } else if s.windowTo != nil {
                WindowBar(state: s).padding(.top, 8)
            }
            Group {
                if s.kind == "NURSE" {
                    let other = s.side == "Sol" ? "Sağ" : "Sol"
                    HStack(spacing: 8) {
                        if s.paused {
                            ActionTile(title: "Devam et", url: "babylog://live/nurse_pause", primary: false, height: 38)
                        } else {
                            ActionTile(title: other, url: "babylog://live/\(other == "Sol" ? "nurse_left" : "nurse_right")", primary: false, height: 38)
                            ActionTile(title: "Duraklat", url: "babylog://live/nurse_pause", primary: false, height: 38)
                        }
                        ActionTile(title: "Bitir", url: "babylog://live/nurse_end", primary: true, height: 38)
                    }
                    .padding(.top, 10)
                } else if s.kind == "PUMP" {
                    // Uygulamayı açar: ml girişi gerekir.
                    ActionTile(title: "Bitir ve ml gir", url: "babylog://live/pump_end", primary: true, height: 38).padding(.top, 10)
                } else if s.kind == "SLEEP" {
                    HStack(spacing: 8) {
                        ActionTile(title: "Uyandı", url: "babylog://live/wake", primary: true, height: 38)
                        ActionTile(title: "Başlangıcı düzelt", url: "babylog://live/edit_sleep", primary: false, height: 38)
                    }
                    .padding(.top, 10)
                } else {
                    HStack(spacing: 8) {
                        ActionTile(title: "Uyudu", url: "babylog://live/sleep", primary: true, height: 38)
                        ActionTile(title: "Emzirme", url: "babylog://add/nurse", primary: false, height: 38)
                    }
                    .padding(.top, 10)
                }
            }
            if let rows = s.rows, !rows.isEmpty {
                Divider().overlay(LA.ink.opacity(0.15)).padding(.top, 8)
                OtherRows(rows: Array(rows.prefix(1))).padding(.top, 6)
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
    }
}

struct BabyLiveActivity: Widget {
    var body: some WidgetConfiguration {
        ActivityConfiguration(for: BabyActivityAttributes.self) { ctx in
            LockCard(name: ctx.state.who(ctx.attributes.babyName), s: ctx.state)
                .activityBackgroundTint(LA.card)
                .activitySystemActionForegroundColor(LA.onContainer)
        } dynamicIsland: { ctx in
            let s = ctx.state
            return DynamicIsland {
                DynamicIslandExpandedRegion(.leading) {
                    HStack(spacing: 10) {
                        AppBadge()
                        Text(s.summary != nil ? s.who(ctx.attributes.babyName) : "\(s.who(ctx.attributes.babyName)) \(s.statusWord)").font(.system(size: 15)).foregroundStyle(LA.islandLight).fixedSize()
                    }
                    .padding(.leading, 4)
                }
                DynamicIslandExpandedRegion(.trailing) {
                    Group { if s.summary == nil { ElapsedText(state: s) } }.font(.system(size: 22, weight: .bold)).monospacedDigit()
                        .foregroundStyle(LA.islandLight).multilineTextAlignment(.trailing).frame(maxWidth: 90, alignment: .trailing)
                        .padding(.trailing, 4)
                }
                DynamicIslandExpandedRegion(.bottom) {
                    if let summary = s.summary {
                        HStack(spacing: 8) {
                            Text(summary).font(.system(size: 15, weight: .semibold)).foregroundStyle(LA.islandLight).lineLimit(2)
                            Spacer()
                            ActionTile(title: "Geri al", url: "babylog://live/live_undo", primary: false, radius: 20, height: 40, secondaryFill: LA.pill, ink: LA.islandLight).frame(width: 96)
                        }
                        .padding(.horizontal, 4)
                    } else {
                    VStack(alignment: .leading, spacing: 0) {
                        if s.kind == "NURSE", let p = s.pausedSeconds {
                            Text("Duraklatıldı · \(Int(p) / 60) dk").font(.system(size: 14)).foregroundStyle(LA.islandMuted)
                        } else if s.kind == "PUMP" {
                            Text([s.note, s.since].compactMap { $0 }.joined(separator: " · ")).font(.system(size: 14)).foregroundStyle(LA.islandMuted)
                            TargetBar(state: s).padding(.top, 10)
                        } else if s.kind == "AWAKE", !s.windowStart.isEmpty {
                            Text("Uyku penceresi \(s.windowStart) – \(s.windowEnd)").font(.system(size: 14)).foregroundStyle(LA.islandMuted)
                        } else if s.kind == "SLEEP" {
                            Text([s.since, s.note].compactMap { $0 }.joined(separator: " · ")).font(.system(size: 14)).foregroundStyle(LA.islandMuted)
                        } else {
                            Text("\(s.side) taraf · \(s.since)").font(.system(size: 14)).foregroundStyle(LA.islandMuted)
                        }
                        if s.kind != "NURSE", s.kind != "PUMP", s.windowTo != nil { WindowBar(state: s).padding(.top, 10) }
                        HStack(spacing: 8) {
                            switch s.kind {
                            case "SLEEP": ActionTile(title: "Uyandı", url: "babylog://live/wake", primary: true, radius: 20, height: 40, secondaryFill: LA.pill, ink: LA.islandLight)
                            case "NURSE":
                                if s.paused { ActionTile(title: "Devam et", url: "babylog://live/nurse_pause", primary: false, radius: 20, height: 40, secondaryFill: LA.pill, ink: LA.islandLight) }
                                ActionTile(title: "Bitir", url: "babylog://live/nurse_end", primary: true, radius: 20, height: 40, secondaryFill: LA.pill, ink: LA.islandLight)
                            case "PUMP": ActionTile(title: "Bitir ve ml gir", url: "babylog://live/pump_end", primary: true, radius: 20, height: 40, secondaryFill: LA.pill, ink: LA.islandLight)
                            default: ActionTile(title: "Uyudu", url: "babylog://live/sleep", primary: true, radius: 20, height: 40, secondaryFill: LA.pill, ink: LA.islandLight)
                            }
                            if !(s.kind == "NURSE" && s.paused) {
                                ActionTile(title: "Uygulamayı aç", url: "babylog://open", primary: false, radius: 20, height: 40, secondaryFill: LA.pill, ink: LA.islandLight)
                            }
                        }
                        .padding(.top, 12)
                        if let rows = s.rows, !rows.isEmpty { OtherRows(rows: rows, island: true).padding(.top, 10) }
                    }
                    .padding(.horizontal, 4)
                    }
                }
            } compactLeading: {
                Image(systemName: s.summary != nil ? "checkmark" : s.islandIcon).font(.system(size: 14, weight: .semibold)).foregroundStyle(s.islandTint)
            } compactTrailing: {
                Group { if s.summary == nil { ElapsedText(state: s) } else { Text("Bitti") } }.font(.system(size: 14, weight: .bold)).monospacedDigit()
                    .foregroundStyle(LA.islandLight).frame(maxWidth: 52)
            } minimal: {
                Image(systemName: s.islandIcon).foregroundStyle(s.islandTint)
            }
            .widgetURL(URL(string: "babylog://open"))
        }
    }
}

// MARK: - Yeni ana ekran widget'ları (Bugün · Hızlı kayıt · Anı · Süt stoğu · Aile akışı)

/// Uygulamanın açık tema renkleri + seçili aksan (StandBy / tonlu modda sistem renklendirir).
private enum W {
    static var bg: Color { LA.container }
    static var ink: Color { LA.onContainer }
    static var muted: Color { LA.onContainer.opacity(0.7) }
    static var primary: Color { LA.accentPrimary }
}

struct SimpleEntry: TimelineEntry { let date: Date }
struct SimpleProvider: TimelineProvider {
    func placeholder(in context: Context) -> SimpleEntry { .init(date: Date()) }
    func getSnapshot(in context: Context, completion: @escaping (SimpleEntry) -> Void) { completion(.init(date: Date())) }
    func getTimeline(in context: Context, completion: @escaping (Timeline<SimpleEntry>) -> Void) {
        completion(Timeline(entries: [.init(date: Date())], policy: .after(Date().addingTimeInterval(15 * 60))))
    }
}

/// Ortak çerçeve: StandBy ve tonlu modda arka plan kaldırılabilir; metin renkleri sisteme bırakılır.
private struct WidgetCard<Content: View>: View {
    @Environment(\.widgetRenderingMode) private var mode
    let url: String
    @ViewBuilder let content: () -> Content
    var body: some View {
        content()
            .foregroundStyle(mode == .fullColor ? W.ink : Color.primary)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .containerBackground(for: .widget) { W.bg }
            .widgetURL(URL(string: url))
    }
}

private func dayEvents() -> [(type: String, time: String)] {
    (groupDefaults.string(forKey: "widget_day_events") ?? "").split(separator: "\n").compactMap { line in
        let p = line.split(separator: "|", maxSplits: 1).map(String.init)
        return p.count == 2 ? (p[0], p[1]) : nil
    }
}

private func minutesOfDay(_ hhmm: String) -> Double {
    let p = hhmm.split(separator: ":").compactMap { Double($0) }
    return p.count >= 2 ? p[0] * 60 + p[1] : 0
}

private func dotColor(_ type: String) -> Color {
    switch type {
    case "SLEEP", "WAKE": return Color(hex: 0x6F7FB8)
    case "NURSE", "FEED", "FOOD": return W.primary
    case "DIAPER", "PEE", "POOP": return Color(hex: 0xB8894F)
    default: return W.muted
    }
}

/// systemLarge: Bugün özeti + gün şeridi (00–24 saat, her kayıt bir nokta).
struct BabyTodayWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "BabyTodayWidget", provider: SimpleProvider()) { _ in
            let ev = dayEvents()
            WidgetCard(url: "babylog://open") {
                VStack(alignment: .leading, spacing: 10) {
                    Text("\(groupDefaults.string(forKey: "widget_baby_name") ?? "Bebeğiniz") · bugün").font(.headline)
                    let status = groupDefaults.string(forKey: "widget_status") ?? ""
                    if !status.isEmpty { Text(status).font(.subheadline.weight(.semibold)).foregroundStyle(W.primary).widgetAccentable() }
                    GeometryReader { g in
                        ZStack(alignment: .leading) {
                            Capsule().fill(W.ink.opacity(0.12)).frame(height: 8)
                            ForEach(Array(ev.enumerated()), id: \.offset) { _, e in
                                Circle().fill(dotColor(e.type)).frame(width: 10, height: 10)
                                    .offset(x: CGFloat(minutesOfDay(e.time) / 1440) * (g.size.width - 10))
                            }
                        }
                    }
                    .frame(height: 12)
                    HStack { Text("00"); Spacer(); Text("12"); Spacer(); Text("24") }.font(.caption2).foregroundStyle(W.muted)
                    HStack(spacing: 8) {
                        TodayStat(label: "Beslenme", value: ev.filter { ["NURSE", "FEED", "FOOD"].contains($0.type) }.count)
                        TodayStat(label: "Bez", value: ev.filter { ["DIAPER", "PEE", "POOP"].contains($0.type) }.count)
                        TodayStat(label: "Uyku", text: groupDefaults.string(forKey: "widget_sleep_today") ?? "0:00")
                    }
                    Text("SON KAYITLAR").font(.caption2.bold()).foregroundStyle(W.muted)
                    ForEach(Array(ev.suffix(4).reversed().enumerated()), id: \.offset) { _, e in
                        HStack { Circle().fill(dotColor(e.type)).frame(width: 8, height: 8); Text(trType(e.type)); Spacer(); Text(e.time).monospacedDigit().foregroundStyle(W.muted) }
                            .font(.subheadline)
                    }
                    Spacer(minLength: 0)
                }
            }
        }
        .configurationDisplayName("Bugün")
        .description("Günün şeridi ve son kayıtlar.")
        .supportedFamilies([.systemLarge])
    }
}

private func trType(_ t: String) -> String {
    switch t { case "SLEEP": return "Uyku"; case "WAKE": return "Uyandı"; case "NURSE": return "Emzirme"; case "FEED": return "Mama"; case "FOOD": return "Ek gıda"; case "DIAPER", "PEE", "POOP": return "Bez"; default: return "Kayıt" }
}

private struct TodayStat: View {
    let label: String; var value: Int = 0; var text: String? = nil
    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(text ?? "\(value)").font(.title3.bold()).monospacedDigit()
            Text(label).font(.caption).foregroundStyle(W.muted)
        }
        .frame(maxWidth: .infinity, alignment: .leading).padding(10)
        .background(W.ink.opacity(0.08), in: RoundedRectangle(cornerRadius: 12))
    }
}

/// systemMedium: etkileşimli hızlı kayıt (uygulamayı açmadan), kayıttan sonra "Geri al".
struct BabyQuickWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "BabyQuickWidget", provider: SimpleProvider()) { _ in
            let sleeping = (groupDefaults.string(forKey: "widget_status") ?? "").hasPrefix("Uyuyor")
            let undo = groupDefaults.string(forKey: "widget_undo_id") != nil
            WidgetCard(url: "babylog://open") {
                VStack(alignment: .leading, spacing: 8) {
                    Text(groupDefaults.string(forKey: "widget_baby_name") ?? "Bebeğiniz").font(.headline)
                    HStack(spacing: 8) {
                        QuickButton(title: sleeping ? "Uyandı" : "Uyudu", icon: sleeping ? "sun.max" : "moon", action: sleeping ? "wake" : "sleep")
                        QuickButton(title: "Mama", icon: "drop", action: "w_feed")
                        QuickButton(title: "Bez", icon: "figure.child", action: "w_diaper")
                    }
                    if undo {
                        Button(intent: LiveActionIntent(action: "w_undo")) {
                            Text("\(groupDefaults.string(forKey: "widget_undo_label") ?? "Kayıt") kaydedildi · Geri al")
                                .font(.caption.weight(.semibold)).frame(maxWidth: .infinity, minHeight: 28)
                                .background(W.ink.opacity(0.08), in: Capsule())
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
        .configurationDisplayName("Hızlı kayıt")
        .description("Uyku, mama ve bezi tek dokunuşla kaydedin.")
        .supportedFamilies([.systemMedium])
    }
}

private struct QuickButton: View {
    let title: String, icon: String, action: String
    var body: some View {
        Button(intent: LiveActionIntent(action: action)) {
            VStack(spacing: 4) { Image(systemName: icon); Text(title).font(.caption.bold()) }
                .foregroundStyle(.white)
                .frame(maxWidth: .infinity, minHeight: 56)
                .background(W.primary, in: RoundedRectangle(cornerRadius: 14))
        }
        .buttonStyle(.plain)
    }
}

/// systemSmall: en yeni ilk an.
struct BabyMemoryWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "BabyMemoryWidget", provider: SimpleProvider()) { _ in
            WidgetCard(url: "babylog://open") {
                VStack(alignment: .leading, spacing: 4) {
                    Image(systemName: "sparkles").foregroundStyle(W.primary).widgetAccentable()
                    Spacer(minLength: 0)
                    if let t = groupDefaults.string(forKey: "widget_memory_title") {
                        Text(t).font(.headline).lineLimit(2)
                        Text(groupDefaults.string(forKey: "widget_memory_date") ?? "").font(.caption).foregroundStyle(W.muted)
                    } else {
                        Text("İlk anlar burada birikecek").font(.subheadline)
                    }
                }
            }
        }
        .configurationDisplayName("Anı").description("En yeni ilk an.").supportedFamilies([.systemSmall])
    }
}

/// systemSmall: süt stoğu.
struct BabyMilkWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "BabyMilkWidget", provider: SimpleProvider()) { _ in
            WidgetCard(url: "babylog://open") {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Süt stoğu").font(.caption).foregroundStyle(W.muted)
                    Spacer(minLength: 0)
                    Text("\(groupDefaults.integer(forKey: "widget_milk_ml")) ml").font(.title2.bold()).monospacedDigit().widgetAccentable()
                    Text("\(groupDefaults.integer(forKey: "widget_milk_bags")) poşet").font(.caption).foregroundStyle(W.muted)
                }
            }
        }
        .configurationDisplayName("Süt stoğu").description("Saklanan süt miktarı.").supportedFamilies([.systemSmall])
    }
}

/// systemSmall: aile akışı (diğer ebeveynlerin son kayıtları).
struct BabyFamilyWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "BabyFamilyWidget", provider: SimpleProvider()) { _ in
            let rows = (groupDefaults.string(forKey: "widget_family") ?? "").split(separator: "\n").map { $0.split(separator: "|").map(String.init) }.filter { $0.count == 3 }
            WidgetCard(url: "babylog://open") {
                VStack(alignment: .leading, spacing: 6) {
                    Text("Aile akışı").font(.caption).foregroundStyle(W.muted)
                    if rows.isEmpty { Text("Ailedeki diğer kişilerin kayıtları burada görünür").font(.caption) }
                    ForEach(Array(rows.enumerated()), id: \.offset) { _, r in
                        VStack(alignment: .leading, spacing: 0) {
                            Text("\(r[0]) · \(r[1])").font(.caption.weight(.semibold)).lineLimit(1)
                            Text(r[2]).font(.caption2).foregroundStyle(W.muted).monospacedDigit()
                        }
                    }
                    Spacer(minLength: 0)
                }
            }
        }
        .configurationDisplayName("Aile akışı").description("Diğer ebeveynlerin son kayıtları.").supportedFamilies([.systemSmall])
    }
}

// MARK: - Kontrol Merkezi (iOS 18): uyku başlat / bitir
@available(iOSApplicationExtension 18.0, *)
struct SleepControl: ControlWidget {
    var body: some ControlWidgetConfiguration {
        StaticControlConfiguration(kind: "BabySleepControl") {
            ControlWidgetToggle("Uyku", isOn: (groupDefaults.string(forKey: "widget_status") ?? "").hasPrefix("Uyuyor"), action: SleepToggleIntent()) { on in
                Label(on ? "Uyuyor" : "Uyanık", systemImage: on ? "moon.fill" : "sun.max")
            }
        }
        .displayName("Uyku başlat / bitir")
    }
}

/// Uygulama hedefinde de aynı adla tanımlı; LiveActivityIntent olduğu için uygulama sürecinde çalışır.
@available(iOSApplicationExtension 18.0, *)
struct SleepToggleIntent: SetValueIntent, LiveActivityIntent {
    static var title: LocalizedStringResource = "Uyku başlat / bitir"
    static var isDiscoverable: Bool = false
    @Parameter(title: "Uyuyor") var value: Bool
    init() {}
    func perform() async throws -> some IntentResult { .result() }
}
