import SwiftUI
import Charts
import ComposeApp

struct GrowthView: View {
    @ObservedObject var store: BabyLogStore
    let baby: IOSBaby
    @State private var showAdd = false
    @State private var metric = GrowthChartMetric.weight
    private var growth: [IOSGrowth] { store.state?.growth ?? [] }
    private var sizeDetails: [String] { (store.state?.events ?? []).filter { $0.type == "SIZE" }.compactMap(\.detail) }
    var body: some View {
        NavigationStack {
            ScrollView { VStack(alignment: .leading, spacing: 22) {
                HStack(alignment: .bottom) { VStack(alignment: .leading, spacing: 3) { Text("\(baby.name) · \(ageText)").font(.subheadline).foregroundStyle(Brand.muted); Text("Büyüme").font(.system(size: 34, weight: .bold, design: .rounded)) }; Spacer(); if !growth.isEmpty { Button("Ölçüm ekle") { showAdd = true }.buttonStyle(.borderedProminent).tint(Brand.green) } }
                if let latest = growth.last {
                    HStack(spacing: 12) { GrowthMetric(label: "Kilo · \(latest.date)", value: latest.weightKg.map { String(format: "%.1f kg", $0.doubleValue) } ?? "—"); GrowthMetric(label: "Boy · \(latest.date)", value: latest.heightCm.map { String(format: "%.1f cm", $0.doubleValue) } ?? "—") }
                    Picker("Ölçüm", selection: $metric) { ForEach(GrowthChartMetric.allCases) { Text($0.title).tag($0) } }.pickerStyle(.segmented)
                    GrowthChart(store: store, entries: growth, metric: metric, baby: baby)
                    trend
                    SectionTitle("Ölçümler")
                    ForEach(growth.reversed(), id: \.id) { item in
                        HStack(spacing: 12) { Image(systemName: "ruler.fill").frame(width: 38, height: 38).background(Brand.green.opacity(0.1)).foregroundStyle(Brand.green).clipShape(Circle()); VStack(alignment: .leading, spacing: 3) { Text(item.date).font(.headline); Text([item.weightKg.map { String(format: "%.1f kg", $0.doubleValue) }, item.heightCm.map { String(format: "%.1f cm", $0.doubleValue) }].compactMap { $0 }.joined(separator: " · ")).font(.subheadline).foregroundStyle(Brand.muted) }; Spacer(); Button(role: .destructive) { store.deleteGrowth(item.id) } label: { Image(systemName: "trash").frame(width: 44, height: 44) }.accessibilityLabel("Büyüme ölçümünü sil") }.padding(.vertical, 5); Divider()
                    }
                    SectionTitle("Bedenler")
                    HStack(spacing: 10) { GrowthMetric(label: "KIYAFET", value: latestSize("Kıyafet") ?? "—"); GrowthMetric(label: "BEZ", value: latestSize("Bez").map { "\($0) numara" } ?? "—"); GrowthMetric(label: "AYAKKABI", value: latestSize("Ayakkabı") ?? "—") }
                    if latestSize("Bez") == "3" { Label("Bez bedeni sınıra yaklaşıyor olabilir.", systemImage: "bell.fill").font(.footnote).foregroundStyle(.orange) }
                    Text("Büyüme eğrileri tek bir ölçümden yorumlanmamalıdır. Değerleri çocuğunuzun doktoruyla birlikte değerlendirin.").font(.footnote).foregroundStyle(Brand.muted)
                } else {
                    FeatureCard(icon: "chart.line.uptrend.xyaxis", color: Brand.green, title: "Henüz ölçüm yok", text: "Doğum kilosu ve boyuyla başlayın. Ölçümler eklendikçe eğilim grafiği oluşacak.")
                    Button { showAdd = true } label: { Text("İlk ölçümü ekle").font(.headline).frame(maxWidth: .infinity).padding(.vertical, 12) }.buttonStyle(.borderedProminent).tint(Brand.green)
                }
            }.padding(.horizontal, 20).padding(.top, 12).padding(.bottom, 30) }.background(Brand.cream).toolbar(.hidden, for: .navigationBar)
        }.sheet(isPresented: $showAdd) { AddGrowthSheet(store: store) }
    }
    @ViewBuilder private var trend: some View {
        let points = growth.compactMap { metric.value($0).map { $0.doubleValue } }
        if points.count >= 2 {
            let change = points[points.count - 1] - points[points.count - 2]
            Text("Son iki ölçüm arasında \(String(format: "%.1f", abs(change))) \(metric.unit) \(change >= 0 ? "artış" : "azalış") kaydedildi.").font(.subheadline).foregroundStyle(Brand.ink)
        } else { Text("Eğilimi yorumlamak için en az iki ölçüm ekleyin.").font(.subheadline).foregroundStyle(Brand.muted) }
    }
    private var ageText: String { guard let birth = Date.isoDay.date(from: baby.birthDate) else { return "" }; let parts = Calendar.current.dateComponents([.month, .day], from: birth, to: Date()); return "\(max(0, parts.month ?? 0)) ay \(max(0, parts.day ?? 0)) gün" }
    private func latestSize(_ kind: String) -> String? { sizeDetails.first { $0.hasPrefix("\(kind) · ") }?.components(separatedBy: " · ").dropFirst().first }
}

enum GrowthChartMetric: String, CaseIterable, Identifiable {
    case weight, height
    var id: String { rawValue }
    var title: String { self == .weight ? "Kilo" : "Boy" }
    var unit: String { self == .weight ? "kg" : "cm" }
    func value(_ growth: IOSGrowth) -> KotlinDouble? { self == .weight ? growth.weightKg : growth.heightCm }
}

struct GrowthChart: View {
    @ObservedObject var store: BabyLogStore
    let entries: [IOSGrowth]
    let metric: GrowthChartMetric
    let baby: IOSBaby
    private var points: [(date: Date, value: Double)] { entries.compactMap { row in guard let date = Date.isoDay.date(from: row.date), let value = metric.value(row)?.doubleValue else { return nil }; return (date, value) } }
    private var references: [GrowthReferencePoint] {
        guard let birth = Date.isoDay.date(from: baby.birthDate) else { return [] }
        return points.compactMap { point in
            let days = Calendar.current.dateComponents([.day], from: birth, to: point.date).day ?? 0
            guard let value = store.growthReference(metric: metric.rawValue, gender: baby.gender, ageMonths: Double(max(0, days)) / 30.4375) else { return nil }
            return GrowthReferencePoint(date: point.date, low: value.low, median: value.median, high: value.high)
        }
    }
    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            if points.isEmpty { VStack(spacing: 8) { Image(systemName: "chart.line.uptrend.xyaxis").font(.title).foregroundStyle(Brand.muted); Text("\(metric.title) kaydı yok").font(.headline); Text("Bu ölçüm için değer ekleyin.").font(.subheadline).foregroundStyle(Brand.muted) }.frame(maxWidth: .infinity).padding(.vertical, 38) }
            else {
                Chart(points, id: \.date) { point in
                    ForEach(references) { reference in
                        AreaMark(x: .value("Tarih", reference.date), yStart: .value("P3", reference.low), yEnd: .value("P97", reference.high)).foregroundStyle(Brand.green.opacity(0.10)).interpolationMethod(.monotone)
                        LineMark(x: .value("Tarih", reference.date), y: .value("P50", reference.median)).foregroundStyle(Brand.muted.opacity(0.7)).lineStyle(StrokeStyle(lineWidth: 1.2, dash: [5, 4])).interpolationMethod(.monotone)
                    }
                    LineMark(x: .value("Tarih", point.date), y: .value(metric.title, point.value)).foregroundStyle(Brand.green).lineStyle(StrokeStyle(lineWidth: 2.5, lineCap: .round, lineJoin: .round)).interpolationMethod(.monotone)
                    PointMark(x: .value("Tarih", point.date), y: .value(metric.title, point.value)).foregroundStyle(Brand.green).symbolSize(55)
                }.chartYAxisLabel(metric.unit).chartXAxis { AxisMarks(values: .automatic(desiredCount: 4)) { value in AxisGridLine().foregroundStyle(Brand.line); AxisValueLabel(format: .dateTime.month(.abbreviated).day()) } }.chartYAxis { AxisMarks(position: .leading) { AxisGridLine().foregroundStyle(Brand.line); AxisValueLabel() } }.frame(height: 255).accessibilityLabel("\(baby.name) için \(metric.title.lowercased()) büyüme grafiği. Açık alan Dünya Sağlık Örgütü P3 ile P97 referans aralığıdır.")
                HStack(spacing: 8) { Circle().fill(Brand.green).frame(width: 8, height: 8); Text(baby.name).font(.caption).foregroundStyle(Brand.muted); if !references.isEmpty { Rectangle().fill(Brand.green.opacity(0.15)).frame(width: 16, height: 8); Text("DSÖ P3–P97").font(.caption).foregroundStyle(Brand.muted) }; Spacer(); Text("\(points.count) ölçüm").font(.caption).foregroundStyle(Brand.muted) }
            }
        }.padding(16).background(Brand.surface).clipShape(RoundedRectangle(cornerRadius: 18))
    }
}

struct GrowthReferencePoint: Identifiable {
    var id: Date { date }
    let date: Date, low: Double, median: Double, high: Double
}

struct AddGrowthSheet: View {
    @ObservedObject var store: BabyLogStore
    @Environment(\.dismiss) private var dismiss
    @State private var weight = ""
    @State private var height = ""
    @State private var head = ""
    @State private var place = ""
    @State private var clothes = ""
    @State private var diaper = ""
    @State private var shoe = ""
    private var weightSuggestion: Double? { guard let value = weight.number, value > 30 else { return nil }; return value / 10 }
    var body: some View { NavigationStack { Form { Section("Ölçüm") { DatePicker("Tarih", selection: .constant(Date()), displayedComponents: .date); TextField("Kilo (kg)", text: $weight).keyboardType(.decimalPad); if let suggestion = weightSuggestion { Button("Olası yazım hatası: \(weight) yerine \(String(format: "%.2f", suggestion)) kg mı?") { weight = String(format: "%.2f", suggestion).replacingOccurrences(of: ".", with: ",") }.foregroundStyle(.orange) }; TextField("Boy (cm)", text: $height).keyboardType(.decimalPad); TextField("Baş çevresi (cm) · isteğe bağlı", text: $head).keyboardType(.decimalPad); TextField("Ölçüm yeri", text: $place) }; Section("Bedenler · isteğe bağlı") { TextField("Kıyafet bedeni", text: $clothes); TextField("Bez numarası", text: $diaper).keyboardType(.numberPad); TextField("Ayakkabı numarası", text: $shoe).keyboardType(.decimalPad) } }.navigationTitle("Yeni ölçüm").navigationBarTitleDisplayMode(.inline).toolbar { ToolbarItem(placement: .cancellationAction) { Button("Vazgeç") { dismiss() } }; ToolbarItem(placement: .confirmationAction) { Button("Kaydet") { store.addGrowth(height: height.number, weight: weight.number); if !head.trimmed.isEmpty { store.addEvent("SIZE", detail: "Baş çevresi · \(head) cm" + (place.trimmed.isEmpty ? "" : " · \(place.trimmed)")) }; if !clothes.trimmed.isEmpty { store.addEvent("SIZE", detail: "Kıyafet · \(clothes.trimmed)") }; if !diaper.trimmed.isEmpty { store.addEvent("SIZE", detail: "Bez · \(diaper.trimmed)") }; if !shoe.trimmed.isEmpty { store.addEvent("SIZE", detail: "Ayakkabı · \(shoe.trimmed)") }; dismiss() }.disabled(height.number == nil && weight.number == nil && head.trimmed.isEmpty && clothes.trimmed.isEmpty && diaper.trimmed.isEmpty && shoe.trimmed.isEmpty) } } } }
}

