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
    let entry: BabyLogEntry
    private var kind: String { groupDefaults.string(forKey: "widget_kind") ?? "" }
    private var since: Date { Date(timeIntervalSince1970: groupDefaults.double(forKey: "widget_kind_since")) }
    private let paper = Color(hex: 0xFFFCF7), track = Color(hex: 0xF0EEE8), muted = Color(hex: 0x5D655F), ink = Color(hex: 0x202522)
    var body: some View {
        Group {
            if family == .systemSmall { small } else { medium }
        }
        .widgetURL(URL(string: "babylog://open"))
    }

    // Tasarım: küçük · uyanık (beyaz) ya da uyuyor (primary zemin)
    @ViewBuilder private var small: some View {
        if kind == "SLEEP" {
            VStack(spacing: 4) {
                NiniGlyph(body_: Color(hex: 0xBFE0D8), eye: LA.accentPrimary, pose: .sleep, size: 56)
                Text(since, style: .timer).font(.system(size: 22, weight: .semibold)).monospacedDigit().multilineTextAlignment(.center)
                Text("uyuyor").font(.system(size: 11)).opacity(0.85)
            }
            .foregroundStyle(.white)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .containerBackground(LA.accentPrimary, for: .widget)
        } else {
            let next = groupDefaults.string(forKey: "widget_next_sleep") ?? ""
            let nextAt = groupDefaults.double(forKey: "widget_next_sleep_at")
            VStack(alignment: .leading, spacing: 0) {
                HStack(alignment: .top) {
                    Text(kind == "AWAKE" ? "Uyanık" : entry.babyName).font(.system(size: 11)).foregroundStyle(muted)
                    Spacer()
                    NiniGlyph(body_: LA.accentPrimary, eye: paper, pose: .happy, size: 30)
                }
                if kind == "AWAKE" {
                    Text(since, style: .timer).font(.system(size: 30, weight: .semibold)).monospacedDigit().foregroundStyle(ink)
                    if !next.isEmpty { Text("Uyku ~\(next)").font(.system(size: 11)).foregroundStyle(muted) }
                    Spacer(minLength: 0)
                    if nextAt > since.timeIntervalSince1970 {
                        ProgressView(timerInterval: since...Date(timeIntervalSince1970: nextAt), countsDown: false, label: { EmptyView() }, currentValueLabel: { EmptyView() })
                            .progressViewStyle(.linear).tint(LA.accentPrimary)
                    }
                } else {
                    Text(entry.lastRecord.isEmpty ? "—" : entry.lastRecord).font(.system(size: 22, weight: .semibold)).foregroundStyle(ink).lineLimit(2).minimumScaleFactor(0.7)
                    Text(entry.lastTime.isEmpty ? "İlk kaydı ekleyin" : entry.lastTime).font(.system(size: 11)).foregroundStyle(muted)
                    Spacer(minLength: 0)
                }
            }
            .containerBackground(Color.white, for: .widget)
        }
    }

    // Tasarım: orta · "Nini diyor ki" + 4 hızlı düğme
    private var medium: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 10) {
                NiniGlyph(body_: LA.accentPrimary, eye: paper, pose: .awake, size: 44)
                VStack(alignment: .leading, spacing: 1) {
                    Text("Nini diyor ki").font(.system(size: 11)).foregroundStyle(muted)
                    Text(niniLine).font(.system(size: 13, weight: .semibold)).foregroundStyle(ink).lineLimit(2)
                }
                Spacer(minLength: 0)
            }
            Spacer(minLength: 0)
            HStack(spacing: 6) {
                MiniTile(icon: "moon.zzz", url: "babylog://add/sleep", track: track, ink: ink)
                MiniTile(icon: "drop", url: "babylog://add/nurse", track: track, ink: ink)
                MiniTile(icon: "waterbottle", url: "babylog://add/feed", track: track, ink: ink)
                MiniTile(icon: "figure.child", url: "babylog://add/diaper", track: track, ink: ink)
            }
        }
        .containerBackground(Color.white, for: .widget)
    }

    /// Yalnızca kayıtlardan çıkan bilgi; 2,5 saati geçince nazik hatırlatma.
    private var niniLine: String {
        let t = groupDefaults.double(forKey: "widget_last_feed_at")
        guard t > 0 else { return "İlk beslenmeyi kaydedince burada özetlerim." }
        let mins = Int(Date().timeIntervalSince1970 - t) / 60
        let ago = mins >= 60 ? "\(mins / 60) sa\(mins % 60 > 0 ? " \(mins % 60) dk" : "")" : "\(mins) dk"
        if kind == "SLEEP" { return "Uyuyor. Son beslenme \(ago) önce." }
        return mins >= 150 ? "Son beslenme \(ago) önce. Yakında acıkabilir." : "Son beslenme \(ago) önce."
    }
}

private struct MiniTile: View {
    let icon: String, url: String, track: Color, ink: Color
    var body: some View {
        Link(destination: URL(string: url)!) {
            Image(systemName: icon).font(.system(size: 16)).foregroundStyle(ink)
                .frame(maxWidth: .infinity, minHeight: 36).background(track, in: RoundedRectangle(cornerRadius: 12))
        }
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
        BabyEmergencyWidget()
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
    // Tasarım: renk sisteme bırakılır (vibrant / accented); Nini sade çizgi (beyaz gövde, saydam gözler).
    private var kind: String { groupDefaults.string(forKey: "widget_kind") ?? "" }
    var body: some View {
        switch family {
        case .accessoryCircular:
            ZStack {
                AccessoryWidgetBackground()
                VStack(spacing: -2) {
                    NiniGlyph(body_: .white, eye: Color.black.opacity(0.55), pose: kind == "SLEEP" ? .sleep : .happy, size: 36, z: false).widgetAccentable()
                    Text(entry.sleepToday).font(.system(size: 11, weight: .bold)).monospacedDigit()
                }
            }
            .widgetURL(URL(string: "babylog://open"))
            .containerBackground(.clear, for: .widget)
        default:
            let next = groupDefaults.string(forKey: "widget_next_sleep") ?? ""
            let wakeAt = groupDefaults.double(forKey: "widget_wake_at")
            HStack(spacing: 8) {
                NiniGlyph(body_: .white, eye: Color.black.opacity(0.55), pose: .sleep, size: 40, z: true).widgetAccentable()
                VStack(alignment: .leading, spacing: 0) {
                    if kind == "SLEEP" {
                        Text("Uyuyor").font(.system(size: 11)).opacity(0.8)
                        if wakeAt > 0 { Text("~\(hhmm(Date(timeIntervalSince1970: wakeAt))) uyanır").font(.system(size: 18, weight: .bold)) }
                        else { Text(Date(timeIntervalSince1970: groupDefaults.double(forKey: "widget_kind_since")), style: .timer).font(.system(size: 18, weight: .bold)).monospacedDigit() }
                    } else if !next.isEmpty {
                        Text("Sıradaki uyku").font(.system(size: 11)).opacity(0.8)
                        Text("~\(next)").font(.system(size: 18, weight: .bold)).monospacedDigit()
                    } else if let at = entry.lastFeedAt {
                        Text("Son beslenme").font(.system(size: 11)).opacity(0.8)
                        (Text(at, style: .relative) + Text(" önce")).font(.system(size: 16, weight: .bold)).lineLimit(1)
                    } else {
                        Text("BabyLog").font(.system(size: 11)).opacity(0.8)
                        Text("İlk kaydı ekleyin").font(.system(size: 14, weight: .bold))
                    }
                }
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 8)
            .background(RoundedRectangle(cornerRadius: 16).fill(Color.white.opacity(0.14)))
            .widgetURL(URL(string: "babylog://open"))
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
    /// Uyanıklık penceresi geçti: kart ve Dynamic Island uyarı tonları.
    static var warn: Color { Color(hex: 0xA15C18) }
    static var warnIsland: Color { Color(hex: 0xE0A46A) }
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


// MARK: - Nini (tasarımdaki baykuş, viewBox 100)
enum NiniPose { case sleep, happy, awake, think }
struct NiniGlyph: View {
    var body_: Color
    var eye: Color
    var pose: NiniPose = .sleep
    var size: CGFloat = 60
    var z: Bool = true
    /// Düşünceli pozda gözbebekleri ve düşünce baloncukları (tasarım: kartta primary, adada #E0A46A).
    var pupil: Color? = nil
    var body: some View {
        Canvas { ctx, sz in
            let k = sz.width / 100
            func p(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: x * k, y: y * k) }
            var b = Path()
            b.move(to: p(50, 14))
            b.addCurve(to: p(16, 48), control1: p(30, 14), control2: p(16, 27))
            b.addLine(to: p(16, 66))
            b.addCurve(to: p(50, 90), control1: p(16, 80), control2: p(30, 90))
            b.addCurve(to: p(84, 66), control1: p(70, 90), control2: p(84, 80))
            b.addLine(to: p(84, 48))
            b.addCurve(to: p(50, 14), control1: p(84, 27), control2: p(70, 14))
            ctx.fill(b, with: .color(body_))
            var ears = Path(); ears.move(to: p(20, 22)); ears.addLine(to: p(30, 32)); ears.move(to: p(80, 22)); ears.addLine(to: p(70, 32))
            ctx.stroke(ears, with: .color(body_), style: StrokeStyle(lineWidth: 9 * k, lineCap: .round))
            ctx.fill(Path(ellipseIn: CGRect(x: 32 * k, y: 59 * k, width: 36 * k, height: 26 * k)), with: .color(eye.opacity(0.22)))
            for cx in [36.0, 64.0] { ctx.fill(Path(ellipseIn: CGRect(x: (cx - 13) * k, y: 32 * k, width: 26 * k, height: 26 * k)), with: .color(eye)) }
            switch pose {
            case .awake:
                for cx in [36.0, 64.0] {
                    ctx.fill(Path(ellipseIn: CGRect(x: (cx - 5) * k, y: 40 * k, width: 10 * k, height: 10 * k)), with: .color(body_))
                    ctx.fill(Path(ellipseIn: CGRect(x: (cx + 0.4) * k, y: 41.4 * k, width: 3.2 * k, height: 3.2 * k)), with: .color(eye))
                }
            case .think:
                let pc = pupil ?? body_
                for cx in [38.0, 66.0] { ctx.fill(Path(ellipseIn: CGRect(x: (cx - 5) * k, y: 36 * k, width: 10 * k, height: 10 * k)), with: .color(pc)) }
                ctx.fill(Path(ellipseIn: CGRect(x: 82 * k, y: 12 * k, width: 8 * k, height: 8 * k)), with: .color(pc.opacity(0.5)))
                ctx.fill(Path(ellipseIn: CGRect(x: 89 * k, y: 1 * k, width: 10 * k, height: 10 * k)), with: .color(pc.opacity(0.35)))
            case .sleep, .happy:
                var l = Path()
                let y0: CGFloat = pose == .sleep ? 45 : 47, cy: CGFloat = pose == .sleep ? 50 : 40
                for x in [30.0, 58.0] { l.move(to: p(x, y0)); l.addQuadCurve(to: p(x + 12, y0), control: p(x + 6, cy)) }
                ctx.stroke(l, with: .color(body_), style: StrokeStyle(lineWidth: 3.4 * k, lineCap: .round))
            }
            var beak = Path(); beak.move(to: p(46, 56)); beak.addLine(to: p(50, pose == .awake ? 63 : 61)); beak.addLine(to: p(54, 56)); beak.closeSubpath()
            ctx.fill(beak, with: .color(Color(hex: 0xC98A3C)))
            if pose == .sleep && z {
                ctx.draw(Text("z").font(.system(size: 16 * k, weight: .bold)).foregroundColor(body_.opacity(0.6)), at: p(84, 14))
            }
        }
        .frame(width: size, height: size)
        .accessibilityHidden(true)
    }
}

private func mmss(_ secs: Double) -> String { let t = max(Int(secs), 0); return t >= 3600 ? String(format: "%d:%02d:%02d", t / 3600, t / 60 % 60, t % 60) : String(format: "%02d:%02d", t / 60, t % 60) }

/// Tasarım: "Kilit ekranı · açık kart" başlığı (küçük uygulama simgesi + BabyLog).
private struct CardHeader: View {
    var body: some View {
        HStack(spacing: 6) {
            RoundedRectangle(cornerRadius: 4).fill(LA.accentPrimary).frame(width: 16, height: 16)
                .overlay(NiniGlyph(body_: .white, eye: LA.accentPrimary, pose: .awake, size: 12, z: false))
            Text("BabyLog").font(.system(size: 12))
        }
        .opacity(0.7)
        .padding(.bottom, 8)
    }
}

/// Uyku kartı (tasarım birebir): Nini 60 · ad uyuyor · 34pt sayaç · zaman çubuğu · Uyandı.
private struct SleepDesignCard: View {
    let name: String
    let s: BabyActivityAttributes.ContentState
    var body: some View {
        let feedAt: Date? = { let t = groupDefaults.double(forKey: "widget_last_feed_at"); return t > 0 && t < s.start.timeIntervalSince1970 ? Date(timeIntervalSince1970: t) : nil }()
        let wake = s.windowTo
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 10) {
                NiniGlyph(body_: LA.accentPrimary, eye: LA.container, pose: .sleep, size: 44)
                VStack(alignment: .leading, spacing: 0) {
                    Text("\(name) uyuyor").font(.system(size: 13, weight: .semibold)).opacity(0.8)
                    ElapsedText(state: s).font(.system(size: 28, weight: .bold)).monospacedDigit()
                    Text("\(hhmm(s.start))’\(s.start.ablSuffix) beri" + (wake.map { " · ~\(hhmm($0)) uyanır" } ?? "")).font(.system(size: 12)).opacity(0.75)
                }
                Spacer(minLength: 0)
            }
            if let w = wake {
                ProgressView(timerInterval: s.start...max(w, s.start.addingTimeInterval(60)), countsDown: false, label: { EmptyView() }, currentValueLabel: { EmptyView() })
                    .progressViewStyle(.linear).tint(LA.accentPrimary)
                    .background(Capsule().fill(Color.white.opacity(0.6)))
                    .scaleEffect(x: 1, y: 2, anchor: .center)
                    .padding(.top, 8)
                HStack {
                    Text(hhmm(s.start)); Spacer()
                    if let f = feedAt { Text("son beslenme \(hhmm(f))"); Spacer() }
                    Text("~\(hhmm(w))")
                }
                .font(.system(size: 11)).opacity(0.7).padding(.top, 3)
            }
            ActionTile(title: "Uyandı", url: "babylog://live/wake", primary: true, radius: 18, height: 36).padding(.top, 8)
        }
        .foregroundStyle(LA.onContainer)
        .padding(.horizontal, 14).padding(.vertical, 10)
    }
}

/// Emzirme kartı (tasarım birebir): başlık + son taraf, iki taraf kutusu ve aradaki eğik Nini, Taraf değiştir / Bitir.
private struct NurseDesignCard: View {
    let name: String
    let s: BabyActivityAttributes.ContentState
    var body: some View {
        // note: "sides:solSn|sağSn|segmentBaşıMs" (uygulama gönderir; yoksa kutular yalnız etkin tarafı sayar)
        let parts = (s.note ?? "").hasPrefix("sides:") ? s.note!.dropFirst(6).split(separator: "|").compactMap { Double($0) } : []
        let acc: [String: Double] = parts.count == 3 ? ["Sol": parts[0], "Sağ": parts[1]] : [:]
        let segStart = parts.count == 3 ? Date(timeIntervalSince1970: parts[2] / 1000) : s.start
        let last = groupDefaults.string(forKey: "widget_last_feed_side") ?? ""
        VStack(alignment: .leading, spacing: 0) {
            HStack {
                Text("Emzirme · \(hhmm(s.start))"); Spacer()
                if !last.isEmpty && last != "Mama" { Text("son taraf: \(last)") }
            }
            .font(.system(size: 13, weight: .semibold)).opacity(0.8)
            HStack(spacing: 10) {
                sideBox("Sol", acc: acc, segStart: segStart)
                NiniGlyph(body_: LA.accentPrimary, eye: LA.container, pose: .happy, size: 40)
                    .rotationEffect(.degrees(s.side == "Sol" ? -8 : 8))
                sideBox("Sağ", acc: acc, segStart: segStart)
            }
            .padding(.top, 8)
            let other = s.side == "Sol" ? "Sağ" : "Sol"
            HStack(spacing: 8) {
                if s.paused {
                    OutlineTile(title: "Devam et", action: "nurse_pause")
                } else {
                    OutlineTile(title: "Taraf değiştir", action: other == "Sol" ? "nurse_left" : "nurse_right")
                }
                ActionTile(title: "Bitir", url: "babylog://live/nurse_end", primary: true, radius: 18, height: 36)
            }
            .padding(.top, 8)
        }
        .foregroundStyle(LA.onContainer)
        .padding(.horizontal, 14).padding(.vertical, 10)
    }

    @ViewBuilder private func sideBox(_ side: String, acc: [String: Double], segStart: Date) -> some View {
        let active = side == s.side
        VStack(alignment: .leading, spacing: 0) {
            Text(active ? "\(side) · aktif" : side).font(.system(size: 11)).opacity(0.75)
            Group {
                if active && !s.paused {
                    Text(timerInterval: segStart.addingTimeInterval(-(acc[side] ?? 0))...Date.distantFuture, countsDown: false)
                } else if let a = acc[side], a > 0 {
                    Text(mmss(a))
                } else {
                    Text(active ? mmss(s.pausedSeconds ?? 0) : "—")
                }
            }
            .font(.system(size: 20, weight: .bold)).monospacedDigit()
        }
        .padding(.vertical, 5).padding(.horizontal, 10)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(active ? Color.white : Color.white.opacity(0.45), in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(active ? LA.accentPrimary : .clear, lineWidth: 2))
    }
}

/// Çerçeveli ikincil düğme (tasarım: 1.5pt primary çerçeve, saydam zemin).
private struct OutlineTile: View {
    let title: String, action: String
    var body: some View {
        Button(intent: LiveActionIntent(action: action)) {
            Text(title).font(.system(size: 15, weight: .semibold)).foregroundStyle(LA.onContainer)
                .frame(maxWidth: .infinity, minHeight: 44)
                .overlay(Capsule().stroke(LA.accentPrimary, lineWidth: 1.5))
        }
        .buttonStyle(.plain)
    }
}

private extension Date {
    /// "01:48’den" / "03:30’dan" gibi ek (saatin son hecesine göre).
    var ablSuffix: String {
        let m = Calendar.current.component(.minute, from: self)
        let last = m == 0 ? Calendar.current.component(.hour, from: self) % 10 : m % 10
        if m != 0 && m % 10 == 0 { return [10: "dan", 20: "den", 30: "dan", 40: "tan", 50: "den"][m] ?? "den" }
        return [0: "dan", 1: "den", 2: "den", 3: "ten", 4: "ten", 5: "ten", 6: "dan", 7: "den", 8: "den", 9: "dan"][last] ?? "den"
    }
}

/// Kilit ekranındaki kart (tasarım ekran 1 ve 2).
private struct LockCard: View {
    let name: String
    let s: BabyActivityAttributes.ContentState
    var stale: Bool = false
    var body: some View {
        if s.summary != nil {
            SummaryCard(name: name, s: s)
        } else if s.kind == "SLEEP" && (s.rows ?? []).isEmpty {
            SleepDesignCard(name: name, s: s)
        } else if s.kind == "NURSE" && (s.rows ?? []).isEmpty {
            NurseDesignCard(name: name, s: s)
        } else if s.kind == "AWAKE" && (s.rows ?? []).isEmpty && s.windowTo != nil {
            AwakeDesignCard(name: name, s: s, stale: stale)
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
            LockCard(name: ctx.state.who(ctx.attributes.babyName), s: ctx.state, stale: ctx.isStale)
                .activityBackgroundTint(LA.container)
                .activitySystemActionForegroundColor(LA.onContainer)
        } dynamicIsland: { ctx in
            let s = ctx.state
            let name = s.who(ctx.attributes.babyName)
            let over = s.awakeOverdue(stale: ctx.isStale)
            let pose: NiniPose = s.summary != nil ? .happy : (s.kind == "SLEEP" ? .sleep : (s.kind == "NURSE" ? .happy : (s.kind == "AWAKE" ? (over ? .think : .happy) : .awake)))
            let islandTint: Color = over ? LA.warnIsland : LA.islandLight
            return DynamicIsland {
                // Tasarım "GENİŞ": Nini 58 · ad (açık ton) · 30pt sayaç · sağda tek düğme
                DynamicIslandExpandedRegion(.leading) {
                    NiniGlyph(body_: LA.islandLight, eye: Color(hex: 0x141A1C), pose: pose, size: 58, pupil: islandTint).padding(.leading, 4)
                }
                DynamicIslandExpandedRegion(.center) {
                    VStack(alignment: .leading, spacing: 0) {
                        if let summary = s.summary {
                            Text(summary).font(.system(size: 14, weight: .bold)).foregroundStyle(.white).lineLimit(2)
                        } else {
                            Text("\(name) \(s.statusWord)").font(.system(size: 13, weight: .semibold)).foregroundStyle(islandTint)
                            ElapsedText(state: s).font(.system(size: 30, weight: .semibold)).monospacedDigit().foregroundStyle(.white)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                DynamicIslandExpandedRegion(.trailing) {
                    Group {
                        if s.summary != nil { IslandPill(title: "Geri al", action: "live_undo") }
                        else {
                            switch s.kind {
                            case "SLEEP": IslandPill(title: "Uyandı", action: "wake")
                            case "NURSE": IslandPill(title: s.paused ? "Devam" : "Bitir", action: s.paused ? "nurse_pause" : "nurse_end")
                            case "PUMP": Link(destination: URL(string: "babylog://live/pump_end")!) { IslandPillLabel(title: "Bitir") }
                            default: IslandPill(title: "Uyku başlat", action: "sleep", tint: islandTint)
                            }
                        }
                    }
                    .frame(maxHeight: .infinity)
                    .padding(.trailing, 4)
                }
                DynamicIslandExpandedRegion(.bottom) {
                    if let rows = s.rows, !rows.isEmpty, s.summary == nil { OtherRows(rows: rows, island: true).padding(.horizontal, 4) }
                }
            } compactLeading: {
                NiniGlyph(body_: LA.islandLight, eye: .black, pose: pose, size: 26, pupil: islandTint)
            } compactTrailing: {
                Group { if s.summary == nil { ElapsedText(state: s) } else { Text("Bitti") } }
                    .font(.system(size: 14, weight: .semibold)).monospacedDigit()
                    .foregroundStyle(islandTint).frame(maxWidth: 52)
            } minimal: {
                NiniGlyph(body_: LA.islandLight, eye: .black, pose: pose, size: 26, pupil: islandTint)
            }
            .widgetURL(URL(string: "babylog://open"))
        }
    }
}

private struct IslandPillLabel: View {
    let title: String
    var tint: Color = LA.islandLight
    var body: some View {
        Text(title).font(.system(size: 15, weight: .bold)).foregroundStyle(Color(hex: 0x0B1514))
            .padding(.horizontal, 14).frame(height: 40).background(tint, in: Capsule())
    }
}
private struct IslandPill: View {
    let title: String, action: String
    var tint: Color = LA.islandLight
    var body: some View { Button(intent: LiveActionIntent(action: action)) { IslandPillLabel(title: title, tint: tint) }.buttonStyle(.plain) }
}

extension BabyActivityAttributes.ContentState {
    /// Uyanık kartında tahmini uyku saati (pencere sonu) geçti mi? staleDate o ana kurulur.
    func awakeOverdue(stale: Bool) -> Bool {
        guard kind == "AWAKE", let to = windowTo else { return false }
        return stale || Date() >= to
    }
}

/// Uyanık kartı (tasarım "Kilit ekranı · açık kart · uyanık" / "uyanık · pencere geçti" birebir).
private struct AwakeDesignCard: View {
    let name: String
    let s: BabyActivityAttributes.ContentState
    let stale: Bool
    private func dur(_ a: Date, _ b: Date) -> String { let m = max(Int(b.timeIntervalSince(a) / 60), 0); return String(format: "%d:%02d", m / 60, m % 60) }
    var body: some View {
        let over = s.awakeOverdue(stale: stale)
        let to = s.windowTo ?? s.start.addingTimeInterval(3600)
        let from = s.windowFrom ?? to
        // Çubuk uyanıştan tahmini uykuya; ideal aralık soluk bant (tasarımda sonda pay kalır).
        let end = s.start.addingTimeInterval(max(to.timeIntervalSince(s.start) / 0.83, 60))
        let feedAt: Date? = { let t = groupDefaults.double(forKey: "widget_last_feed_at"); return t > 0 ? Date(timeIntervalSince1970: t) : nil }()
        let feedDetail = groupDefaults.string(forKey: "widget_last_feed_detail") ?? ""
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 10) {
                NiniGlyph(body_: LA.accentPrimary, eye: LA.container, pose: over ? .think : .happy, size: 44, pupil: LA.accentPrimary)
                VStack(alignment: .leading, spacing: 0) {
                    Text("\(name) uyanık").font(.system(size: 13, weight: .semibold)).opacity(0.8)
                    Text(timerInterval: s.start...Date.distantFuture, countsDown: false)
                        .font(.system(size: 28, weight: .bold)).monospacedDigit()
                    Group {
                        // Kilit ekranı kartı ~160 pt: son beslenme / yorgunluk uyarısı alt satıra değil buraya.
                        if over { Text("Pencere ") + Text(to, style: .relative) + Text(" önce geçti · yorulmuş olabilir") }
                        else { Text("Sıradaki uyku ~\(hhmm(to))" + (feedAt.map { " · son beslenme \(hhmm($0))" + (feedDetail.isEmpty ? "" : " \(feedDetail)") } ?? "")) }
                    }
                    .lineLimit(1).minimumScaleFactor(0.8)
                    .font(.system(size: 12)).opacity(0.75)
                }
                Spacer(minLength: 0)
            }
            GeometryReader { g in
                let w = g.size.width
                let total = end.timeIntervalSince(s.start)
                let f = { (d: Date) -> CGFloat in CGFloat(min(max(d.timeIntervalSince(s.start) / total, 0), 1)) }
                ZStack(alignment: .leading) {
                    RoundedRectangle(cornerRadius: 4).fill(Color.white.opacity(0.6))
                    RoundedRectangle(cornerRadius: 4).fill(LA.accentPrimary.opacity(0.25))
                        .frame(width: max((f(to) - f(from)) * w, 6)).offset(x: f(from) * w)
                    if over {
                        RoundedRectangle(cornerRadius: 4).fill(LA.warn)
                    } else {
                        ProgressView(timerInterval: s.start...end, countsDown: false, label: { EmptyView() }, currentValueLabel: { EmptyView() })
                            .progressViewStyle(.linear).tint(LA.accentPrimary).scaleEffect(x: 1, y: 2, anchor: .center)
                    }
                }
            }
            .frame(height: 8)
            .padding(.top, 8)
            HStack {
                Text("uyandı \(hhmm(s.start))"); Spacer()
                Text("ideal \(dur(s.start, from))–\(dur(s.start, to))"); Spacer()
                Text("~\(hhmm(to))")
            }
            .font(.system(size: 11)).opacity(0.7).padding(.top, 4)
            HStack(spacing: 8) {
                OutlineTile(title: "Süt", action: "feed")
                Button(intent: LiveActionIntent(action: "sleep")) {
                    Text("Uyku başlat").font(.system(size: 15, weight: .bold)).foregroundStyle(.white)
                        .frame(maxWidth: .infinity, minHeight: 36).background(LA.accentPrimary, in: Capsule())
                }
                .buttonStyle(.plain)
            }
            .padding(.top, 8)
        }
        .foregroundStyle(LA.onContainer)
        .padding(.horizontal, 14).padding(.vertical, 10)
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

// MARK: - Kilit ekranı: acil durum kartı (uygulamadaki "Acil durum kartı" bilgisinden)
struct EmergencyEntry: TimelineEntry { let date: Date }

struct EmergencyProvider: TimelineProvider {
    func placeholder(in context: Context) -> EmergencyEntry { .init(date: Date()) }
    func getSnapshot(in context: Context, completion: @escaping (EmergencyEntry) -> Void) { completion(.init(date: Date())) }
    func getTimeline(in context: Context, completion: @escaping (Timeline<EmergencyEntry>) -> Void) {
        completion(Timeline(entries: [.init(date: Date())], policy: .after(Date().addingTimeInterval(30 * 60))))
    }
}

struct BabyEmergencyWidgetView: View {
    let entry: EmergencyEntry
    private func v(_ k: String) -> String { groupDefaults.string(forKey: k) ?? "" }
    var body: some View {
        let name = v("emergency_name"), blood = v("emergency_blood"), allergy = v("emergency_allergy")
        let parent = v("emergency_parent"), phone = v("emergency_parent_phone")
        VStack(alignment: .leading, spacing: 1) {
            Text("ACİL · " + (name.isEmpty ? "Bebek" : name) + (blood.isEmpty ? "" : " · \(blood)"))
                .font(.system(size: 12, weight: .bold)).lineLimit(1).widgetAccentable()
            Text("Alerji: " + (allergy.isEmpty ? "girilmedi" : allergy)).font(.system(size: 12)).lineLimit(1)
            if !phone.isEmpty { Text((parent.isEmpty ? "Ebeveyn" : parent) + ": " + phone).font(.system(size: 12, weight: .semibold)).lineLimit(1).monospacedDigit() }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .widgetURL(URL(string: "babylog://open"))
        .containerBackground(.clear, for: .widget)
    }
}

struct BabyEmergencyWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "BabyEmergencyWidget", provider: EmergencyProvider()) { BabyEmergencyWidgetView(entry: $0) }
            .configurationDisplayName("Acil durum kartı")
            .description("Kan grubu, alerji ve ebeveyn telefonu kilit ekranında.")
            .supportedFamilies([.accessoryRectangular])
    }
}
