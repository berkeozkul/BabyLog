import SwiftUI
import Charts
import ComposeApp

struct TodayView: View {
    @ObservedObject var store: BabyLogStore
    let baby: IOSBaby
    @State private var showAll = false
    @State private var editing: EventEditTarget?
    @State private var deleted: EventEditTarget?
    @State private var showBabyPicker = false
    private var events: [IOSEvent] { store.state?.events ?? [] }
    private var feedingCount: Int { events.filter { ["NURSE", "FEED", "FOOD", "PUMP"].contains($0.type) }.count }
    private var diaperCount: Int { events.filter { $0.type == "DIAPER" }.count }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 28) {
                    BabyHeader(baby: baby) { showBabyPicker = true }
                    Picker("Görünüm", selection: $showAll) { Text("Bugün").tag(false); Text("Analiz").tag(true) }.pickerStyle(.segmented)
                    if showAll { AnalyticsBlock(events: events) } else { TodaySummary(events: events) }
                    HStack(spacing: 0) {
                        Metric(title: "UYKU", value: sleepValue, subtitle: "bugünkü toplam", color: Brand.blue, icon: "moon.fill")
                        Divider(); Metric(title: "BESLENME", value: "\(feedingCount) kez", subtitle: "bugün", color: Brand.berry, icon: "heart.fill")
                        Divider(); Metric(title: "BEZ", value: "\(diaperCount)", subtitle: "bugün", color: Brand.olive, icon: "figure.child")
                    }.frame(height: 138).overlay(alignment: .top) { Divider() }.overlay(alignment: .bottom) { Divider() }
                    EventTimeline(events: events) { editing = EventEditTarget(event: $0) }
                }.padding(.horizontal, 20).padding(.bottom, 16)
            }.safeAreaInset(edge: .bottom) { QuickActions(store: store) }.background(Brand.cream).toolbar(.hidden, for: .navigationBar)
                .sheet(item: $editing) { target in EventEditView(event: target.event, onSave: { store.updateEvent(target.id, detail: $0); editing = nil }, onDelete: { deleted = target; store.deleteEvent(target.id); editing = nil; DispatchQueue.main.asyncAfter(deadline: .now() + 8) { if deleted?.id == target.id { deleted = nil } } }) }
                .sheet(isPresented: $showBabyPicker) { BabyPickerView(babies: store.state?.babies ?? [], activeId: baby.id) { store.selectBaby($0); showBabyPicker = false } }
                .overlay(alignment: .bottom) { if let deleted { HStack { Text("Kayıt silindi"); Spacer(); Button("Geri al") { store.addEvent(deleted.event.type, detail: deleted.event.detail); self.deleted = nil }.fontWeight(.semibold) }.padding(14).background(Brand.ink).foregroundStyle(Brand.surface).clipShape(RoundedRectangle(cornerRadius: 12)).padding(.horizontal, 20).padding(.bottom, 92) } }
        }
    }
    private var sleepValue: String { let count = events.filter { $0.type.contains("SLEEP") }.count; return count == 0 ? "—" : "\(count) kayıt" }
}

struct BabyHeader: View {
    let baby: IOSBaby
    let onSelect: () -> Void
    var body: some View {
        HStack(spacing: 14) {
            Circle().fill(Color(red: 215/255, green: 233/255, blue: 230/255)).frame(width: 54, height: 54).overlay(Text(String(baby.name.prefix(1))).font(.title2.bold()).foregroundStyle(Brand.darkGreen))
            Button(action: onSelect) { VStack(alignment: .leading, spacing: 3) { HStack(spacing: 5) { Text(baby.name).font(.system(size: 25, weight: .bold, design: .rounded)); Image(systemName: "chevron.down").font(.caption.bold()) }; Text(ageText).font(.subheadline).foregroundStyle(Brand.muted) } }.buttonStyle(.plain).foregroundStyle(Brand.ink).accessibilityHint("Bebek değiştirir")
            Spacer(); Label("Eşitlendi", systemImage: "arrow.triangle.2.circlepath").font(.subheadline.weight(.medium)).foregroundStyle(Brand.green)
        }.padding(.top, 12)
    }
    private var ageText: String { guard let date = Date.isoDay.date(from: baby.birthDate) else { return "" }; let days = max(0, Calendar.current.dateComponents([.day], from: date, to: Date()).day ?? 0); return "\(days) gün" }
}

struct BabyPickerView: View {
    let babies: [IOSBaby]
    let activeId: Int64
    let onSelect: (Int64) -> Void
    @Environment(\.dismiss) private var dismiss
    var body: some View {
        NavigationStack {
            List(babies, id: \.id) { baby in Button { onSelect(baby.id) } label: { HStack(spacing: 14) { Circle().fill(Brand.green.opacity(0.14)).frame(width: 44, height: 44).overlay(Text(String(baby.name.prefix(1))).fontWeight(.semibold)); VStack(alignment: .leading) { Text(baby.name).font(.headline); Text(baby.birthDate).font(.caption).foregroundStyle(Brand.muted) }; Spacer(); if baby.id == activeId { Label("Seçili", systemImage: "checkmark.circle.fill").font(.caption).foregroundStyle(Brand.green) } } }.buttonStyle(.plain) }
                .navigationTitle("Bebek değiştir").navigationBarTitleDisplayMode(.inline).toolbar { Button("Kapat") { dismiss() } }
        }.presentationDetents([.medium, .large])
    }
}

struct TodaySummary: View {
    let events: [IOSEvent]
    var body: some View {
        Grid(alignment: .leading, horizontalSpacing: 20, verticalSpacing: 14) {
            GridRow { Text("SON KAYIT").eyebrow(); Text(events.last.map { EventStyle.forType($0.type).title } ?? "Henüz kayıt yok").font(.title3) }
            GridRow { Text("SIRADA").eyebrow(); Text(events.isEmpty ? "Muhtemelen uyku veya beslenme. Bebeğinizin sinyallerini izleyin." : "Bebeğinizin ritmini takip etmeye devam edin.").font(.title3).fixedSize(horizontal: false, vertical: true) }
        }
    }
}

struct AnalyticsBlock: View {
    let events: [IOSEvent]
    @State private var days = 7
    var body: some View { VStack(alignment: .leading, spacing: 14) { Picker("Dönem", selection: $days) { Text("7 gün").tag(7); Text("14 gün").tag(14); Text("30 gün").tag(30) }.pickerStyle(.segmented); Text("\(days) günlük analiz").font(.title2.bold()); HStack { Metric(title: "UYKU", value: "—", subtitle: "ortalama", color: Brand.blue, icon: "moon.fill"); Metric(title: "BESLENME", value: "\(events.filter { ["NURSE", "FEED", "FOOD"].contains($0.type) }.count)", subtitle: "kayıt", color: Brand.berry, icon: "heart.fill"); Metric(title: "BEZ", value: "\(events.filter { $0.type == "DIAPER" }.count)", subtitle: "kayıt", color: Brand.olive, icon: "figure.child") }; Text("Kayıt olmayan günler ortalamaya dahil edilmez. Daha uzun dönemler eşitlendikçe grafik tamamlanır.").font(.footnote).foregroundStyle(Brand.muted) }.padding(20).background(Brand.surface).clipShape(RoundedRectangle(cornerRadius: 14)) }
}

struct Metric: View {
    let title: String, value: String, subtitle: String, color: Color, icon: String
    var body: some View { VStack(alignment: .leading, spacing: 7) { Label(title, systemImage: icon).font(.caption.bold()).foregroundStyle(color); Text(value).font(.system(size: 25, weight: .semibold, design: .rounded)).foregroundStyle(Brand.ink); Text(subtitle).font(.caption).foregroundStyle(Brand.muted) }.frame(maxWidth: .infinity, alignment: .leading).padding(.horizontal, 10) }
}

struct EventTimeline: View {
    let events: [IOSEvent]
    let onSelect: (IOSEvent) -> Void
    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            Text("Gün seridi").font(.system(size: 27, weight: .bold, design: .rounded))
            if events.isEmpty { Text("İlk kaydınızı aşağıdaki hızlı işlemlerden ekleyin.").foregroundStyle(Brand.muted).padding(.vertical, 20) }
            else { ForEach(events.reversed(), id: \.id) { event in
                let style = EventStyle.forType(event.type)
                Button { onSelect(event) } label: { HStack(spacing: 14) { Image(systemName: style.icon).frame(width: 38, height: 38).background(style.color.opacity(0.12)).foregroundStyle(style.color).clipShape(Circle()); VStack(alignment: .leading, spacing: 3) { Text(style.title).font(.headline); Text(event.detail ?? "Ayrıntı yok").font(.subheadline).foregroundStyle(Brand.muted) }; Spacer(); Text(event.at.timeOnly).font(.subheadline.monospacedDigit()).foregroundStyle(Brand.muted) } }.buttonStyle(.plain).accessibilityHint("Kaydı düzenler")
            } }
        }
    }
}

struct EventEditTarget: Identifiable {
    let event: IOSEvent
    var id: Int64 { event.id }
}

struct EventEditView: View {
    let event: IOSEvent
    let onSave: (String?) -> Void
    let onDelete: () -> Void
    @Environment(\.dismiss) private var dismiss
    @State private var detail: String
    @State private var confirmDelete = false
    init(event: IOSEvent, onSave: @escaping (String?) -> Void, onDelete: @escaping () -> Void) { self.event = event; self.onSave = onSave; self.onDelete = onDelete; _detail = State(initialValue: event.detail ?? "") }
    var body: some View {
        NavigationStack {
            Form {
                Section("Kayıt") { LabeledContent("Tür", value: EventStyle.forType(event.type).title); LabeledContent("Saat", value: event.at.timeOnly); TextField("Not", text: $detail, axis: .vertical) }
                Section { Text("Kimin eklediği: Bu cihaz").foregroundStyle(Brand.muted) }
                Section { Button("Kaydı sil", role: .destructive) { confirmDelete = true }.frame(maxWidth: .infinity) }
            }.navigationTitle("Kaydı düzenle").navigationBarTitleDisplayMode(.inline)
                .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Vazgeç") { dismiss() } }; ToolbarItem(placement: .confirmationAction) { Button("Kaydet") { onSave(detail.trimmed.isEmpty ? nil : detail.trimmed) } } }
                .confirmationDialog("\(EventStyle.forType(event.type).title) kaydı silinsin mi?", isPresented: $confirmDelete, titleVisibility: .visible) { Button("Kaydı sil", role: .destructive, action: onDelete); Button("Vazgeç", role: .cancel) {} } message: { Text("Bu kayıt aile cihazlarından da kaldırılır. 8 saniye içinde geri alabilirsiniz.") }
        }
    }
}

struct QuickActions: View {
    @ObservedObject var store: BabyLogStore
    @State private var action: TodayAction?
    @State private var showAll = false
    @Environment(\.dynamicTypeSize) private var typeSize
    var body: some View {
        Group {
            if typeSize.isAccessibilitySize { LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 10) { buttons }.padding(12) }
            else { ScrollView(.horizontal, showsIndicators: false) { HStack(spacing: 10) { buttons }.padding(.horizontal, 16).padding(.vertical, 12) } }
        }.background(Brand.surface.shadow(.drop(color: .black.opacity(0.06), radius: 8, y: -2)))
        .sheet(item: $action) { EventEntrySheet(store: store, action: $0) }
        .sheet(isPresented: $showAll) { AllRecordsSheet { selected in showAll = false; DispatchQueue.main.asyncAfter(deadline: .now() + 0.25) { action = selected } } }
        .onChange(of: store.pendingQuickAction) { value in guard let value, let target = TodayAction(rawValue: value) else { return }; action = target; store.pendingQuickAction = nil }
    }
    @ViewBuilder private var buttons: some View {
        QuickButton(title: "Emzirme", icon: "heart.fill") { action = .nurse }
        QuickButton(title: "Mama", icon: "drop.fill") { action = .feed }
        QuickButton(title: "Bez", icon: "figure.child") { action = .diaper }
        QuickButton(title: "Uyku", icon: "moon.fill") { action = .sleep }
        QuickButton(title: "Ek gıda", icon: "fork.knife") { action = .food }
        QuickButton(title: "Uyandı", icon: "sun.max.fill") { action = .wake }
        QuickButton(title: "Tümü", icon: "plus") { showAll = true }
    }
}

enum TodayAction: String, Identifiable, CaseIterable {
    case nurse, feed, diaper, sleep, food, wake, pump, temperature, medicine, symptom, note, growth
    var id: String { rawValue }
    var title: String { switch self { case .nurse: "Emzirme"; case .feed: "Formül"; case .diaper: "Bez"; case .sleep: "Uyku"; case .food: "Ek gıda"; case .wake: "Uyandı"; case .pump: "Sağım"; case .temperature: "Ateş"; case .medicine: "İlaç"; case .symptom: "Belirti"; case .note: "Not"; case .growth: "Ölçüm" } }
    var type: String { switch self { case .nurse: "NURSE"; case .feed: "FEED"; case .diaper: "DIAPER"; case .sleep: "SLEEP"; case .food: "FOOD"; case .wake: "WAKE"; case .pump: "PUMP"; case .temperature: "TEMP"; case .medicine: "MED"; case .symptom: "SYMPTOM"; case .note: "NOTE"; case .growth: "GROWTH" } }
    var icon: String { switch self { case .nurse: "heart.fill"; case .feed: "drop.fill"; case .diaper: "figure.child"; case .sleep: "moon.fill"; case .food: "fork.knife"; case .wake: "sun.max.fill"; case .pump: "water.waves"; case .temperature: "thermometer.medium"; case .medicine: "pills.fill"; case .symptom: "bandage.fill"; case .note: "note.text"; case .growth: "ruler.fill" } }
    var color: Color { switch self { case .sleep: Brand.blue; case .diaper: Brand.olive; case .nurse, .feed, .food, .pump: Brand.berry; case .wake, .growth: Brand.green; case .temperature, .medicine, .symptom, .note: .orange } }
}

struct AllRecordsSheet: View {
    let onSelect: (TodayAction) -> Void
    @Environment(\.dismiss) private var dismiss
    private let columns = Array(repeating: GridItem(.flexible(), spacing: 8), count: 3)
    var body: some View {
        NavigationStack {
            ScrollView {
                LazyVGrid(columns: columns, spacing: 8) {
                    ForEach(TodayAction.allCases) { item in
                        Button { onSelect(item) } label: {
                            VStack(spacing: 7) {
                                Image(systemName: item.icon).font(.title3).foregroundStyle(item.color)
                                Text(item.title).font(.caption.weight(.semibold)).foregroundStyle(Brand.ink)
                                Circle().fill(item.color).frame(width: 5, height: 5)
                            }.frame(maxWidth: .infinity).frame(height: 86).background(Brand.surface)
                                .overlay(RoundedRectangle(cornerRadius: 10).stroke(Brand.line)).clipShape(RoundedRectangle(cornerRadius: 10))
                        }.buttonStyle(.plain).accessibilityHint("Yeni \(item.title.lowercased()) kaydı açar")
                    }
                }.padding(20)
            }.background(Brand.cream).navigationTitle("Tüm kayıtlar").navigationBarTitleDisplayMode(.inline)
                .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Kapat") { dismiss() } } }
        }.presentationDetents([.medium, .large]).presentationDragIndicator(.visible)
    }
}

struct EventEntrySheet: View {
    @ObservedObject var store: BabyLogStore
    let action: TodayAction
    @Environment(\.dismiss) private var dismiss
    @State private var primary = ""
    @State private var secondary = ""
    @State private var amount = ""
    @State private var note = ""

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 22) {
                    HStack(spacing: 14) {
                        Image(systemName: action.icon).font(.title2).frame(width: 52, height: 52).background(action.color.opacity(0.12)).foregroundStyle(action.color).clipShape(Circle())
                        VStack(alignment: .leading, spacing: 3) { Text(action.title).font(.title2.bold()); Text("Şimdi · \(Date().formatted(date: .omitted, time: .shortened))").foregroundStyle(Brand.muted) }
                    }
                    actionFields
                    VStack(alignment: .leading, spacing: 8) {
                        Text("Not").font(.subheadline.bold())
                        TextField("İsteğe bağlı", text: $note, axis: .vertical).lineLimit(2...4).padding(14).background(Brand.surface).overlay(RoundedRectangle(cornerRadius: 13).stroke(Brand.line)).clipShape(RoundedRectangle(cornerRadius: 13))
                    }
                    Button { save() } label: { Text("Kaydet").font(.headline).frame(maxWidth: .infinity).padding(.vertical, 15) }
                        .buttonStyle(.plain).foregroundStyle(.white).background(action.color).clipShape(RoundedRectangle(cornerRadius: 15))
                }.padding(20)
            }.background(Brand.cream).navigationTitle("Yeni kayıt").navigationBarTitleDisplayMode(.inline)
                .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Vazgeç") { dismiss() } } }
        }.presentationDetents([.medium, .large]).presentationDragIndicator(.visible)
    }

    @ViewBuilder private var actionFields: some View {
        switch action {
        case .nurse:
            ChoiceSection(title: "Hangi taraf?", options: ["Sol", "Sağ", "Her iki taraf"], selection: $primary, color: action.color)
            ChoiceSection(title: "Süre", options: ["5 dk", "10 dk", "15 dk", "20 dk", "30 dk+"], selection: $amount, color: action.color)
        case .feed:
            ChoiceSection(title: "Ne verdiniz?", options: ["Anne sütü", "Formül mama"], selection: $primary, color: action.color)
            AmountField(title: "Miktar", placeholder: "Örn. 90", suffix: "ml", value: $amount)
        case .diaper:
            ChoiceSection(title: "Ne oldu?", options: ["Islak", "Kaka", "Karışık"], selection: $primary, color: action.color)
            ChoiceSection(title: "Renk (isteğe bağlı)", options: ["Sarı", "Yeşil", "Kahverengi", "Koyu"], selection: $secondary, color: action.color)
        case .sleep:
            ChoiceSection(title: "Ne kadar uyudu?", options: ["30 dk", "45 dk", "1 sa", "1,5 sa", "2 sa+"], selection: $amount, color: action.color)
        case .food:
            VStack(alignment: .leading, spacing: 8) { Text("Besin").font(.subheadline.bold()); TextField("Örn. yoğurt", text: $primary).padding(14).background(Brand.surface).overlay(RoundedRectangle(cornerRadius: 13).stroke(Brand.line)).clipShape(RoundedRectangle(cornerRadius: 13)) }
            ChoiceSection(title: "Tepki", options: ["Sevdi", "Kararsız", "Sevmedi", "Reaksiyon"], selection: $secondary, color: action.color)
            AmountField(title: "Miktar", placeholder: "Örn. 3 kaşık", suffix: "", value: $amount, keyboard: .default)
        case .wake:
            ChoiceSection(title: "Uyanma durumu", options: ["Mutlu", "Sakin", "Huzursuz"], selection: $primary, color: action.color)
        case .pump:
            AmountField(title: "Miktar", placeholder: "Örn. 90", suffix: "ml", value: $amount)
            ChoiceSection(title: "Nereye kaldırıldı?", options: ["Buzdolabı", "Dondurucu", "Kullanıldı"], selection: $primary, color: action.color)
        case .temperature:
            AmountField(title: "Sıcaklık", placeholder: "Örn. 37,4", suffix: "°C", value: $amount)
            ChoiceSection(title: "Ölçüm yeri", options: ["Koltuk altı", "Kulak", "Alın", "Ağız"], selection: $primary, color: action.color)
        case .medicine:
            AmountField(title: "İlaç ve verilen doz", placeholder: "Örn. doktorun önerdiği doz", suffix: "", value: $amount, keyboard: .default)
        case .symptom:
            ChoiceSection(title: "Belirti", options: ["Ateş", "Öksürük", "Burun akıntısı", "Döküntü", "Kusma"], selection: $primary, color: action.color)
        case .note:
            AmountField(title: "Kısa not", placeholder: "Notunuzu yazın", suffix: "", value: $amount, keyboard: .default)
        case .growth:
            AmountField(title: "Ölçüm", placeholder: "Kilo, boy veya baş çevresi", suffix: "", value: $amount, keyboard: .default)
        }
    }

    private func save() {
        let detail = [primary, secondary, amount.isEmpty ? "" : (action == .feed && !amount.lowercased().contains("ml") ? "\(amount) ml" : amount), note]
            .filter { !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }.joined(separator: " · ")
        store.addEvent(action.type, detail: detail.isEmpty ? nil : detail)
        dismiss()
    }
}

struct ChoiceSection: View {
    let title: String, options: [String]
    @Binding var selection: String
    let color: Color
    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(title).font(.subheadline.bold())
            FlexibleChips(options: options, selection: $selection, color: color)
        }
    }
}

struct FlexibleChips: View {
    let options: [String]
    @Binding var selection: String
    let color: Color
    var body: some View {
        FlowLayout(spacing: 8) {
            ForEach(options, id: \.self) { option in
                Button(option) { selection = selection == option ? "" : option }
                    .buttonStyle(.plain).font(.subheadline.weight(.semibold)).padding(.horizontal, 14).padding(.vertical, 10)
                    .foregroundStyle(selection == option ? Color.white : color).background(selection == option ? color : color.opacity(0.10)).clipShape(Capsule())
            }
        }
    }
}

struct AmountField: View {
    let title: String, placeholder: String, suffix: String
    @Binding var value: String
    var keyboard: UIKeyboardType = .decimalPad
    var body: some View { VStack(alignment: .leading, spacing: 8) { Text(title).font(.subheadline.bold()); HStack { TextField(placeholder, text: $value).keyboardType(keyboard); if !suffix.isEmpty { Text(suffix).foregroundStyle(Brand.muted) } }.padding(14).background(Brand.surface).overlay(RoundedRectangle(cornerRadius: 13).stroke(Brand.line)).clipShape(RoundedRectangle(cornerRadius: 13)) } }
}

struct FlowLayout: Layout {
    let spacing: CGFloat
    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        arrange(proposal: proposal, subviews: subviews).size
    }
    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let result = arrange(proposal: ProposedViewSize(width: bounds.width, height: proposal.height), subviews: subviews)
        for (index, point) in result.points.enumerated() { subviews[index].place(at: CGPoint(x: bounds.minX + point.x, y: bounds.minY + point.y), proposal: .unspecified) }
    }
    private func arrange(proposal: ProposedViewSize, subviews: Subviews) -> (size: CGSize, points: [CGPoint]) {
        let width = proposal.width ?? 320
        var x: CGFloat = 0, y: CGFloat = 0, rowHeight: CGFloat = 0
        var points: [CGPoint] = []
        for view in subviews {
            let size = view.sizeThatFits(.unspecified)
            if x > 0 && x + size.width > width { x = 0; y += rowHeight + spacing; rowHeight = 0 }
            points.append(CGPoint(x: x, y: y)); x += size.width + spacing; rowHeight = max(rowHeight, size.height)
        }
        return (CGSize(width: width, height: y + rowHeight), points)
    }
}

struct QuickButton: View {
    let title: String, icon: String, action: () -> Void
    @Environment(\.dynamicTypeSize) private var typeSize
    var body: some View { Button(action: action) { VStack(spacing: 7) { Image(systemName: icon).font(.title2); Text(title).font(.caption.bold()).multilineTextAlignment(.center) }.frame(width: typeSize.isAccessibilitySize ? nil : 72).frame(minHeight: 66).frame(maxWidth: typeSize.isAccessibilitySize ? .infinity : nil) }.buttonStyle(.plain).foregroundStyle(Brand.ink).background(Brand.cream).overlay(RoundedRectangle(cornerRadius: 14).stroke(Brand.line)).clipShape(RoundedRectangle(cornerRadius: 14)).accessibilityHint("Yeni \(title.lowercased()) kaydı açar") }
}

