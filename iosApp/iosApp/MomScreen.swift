import SwiftUI
import Charts
import ComposeApp

struct MomView: View {
    @ObservedObject var store: BabyLogStore
    let baby: IOSBaby
    @State private var epds = false
    @State private var milk = false
    @State private var sleep = false
    @State private var moodEntry: MoodSelection?
    @State private var pump = false
    @State private var useBag: MilkBagTarget?
    private var events: [IOSEvent] { store.state?.events ?? [] }
    private var water: Int { events.filter { $0.type == "WATER" }.count }
    private var mood: String? { events.first { $0.type == "MOOD" }?.detail }
    private var momSleep: String? { events.first { $0.type == "MOMSLEEP" }?.detail }
    private var vitaminDone: Bool { store.state?.careItems.first { $0.key == "mom_vit" }?.doneDates.contains(Date().isoDay) == true }
    var body: some View {
        NavigationStack {
            ScrollView { VStack(alignment: .leading, spacing: 22) {
                VStack(alignment: .leading, spacing: 3) { Text(postpartumText).font(.subheadline).foregroundStyle(Brand.muted); Text("Sizin için").font(.system(size: 34, weight: .bold, design: .rounded)) }
                VStack(alignment: .leading, spacing: 12) { HStack { Text("Bugün nasılsınız?").font(.title3.bold()); Spacer(); Label("Yalnızca sizde", systemImage: "lock.fill").font(.caption).foregroundStyle(Brand.muted) }; HStack(spacing: 7) { ForEach([("😢", "Zor"), ("😔", "Yorgun"), ("😐", "Dengeli"), ("🙂", "İyi"), ("😄", "Çok iyi")], id: \.0) { face, label in Button { moodEntry = MoodSelection(value: face) } label: { VStack(spacing: 5) { Text(face).font(.title2); Text(label).font(.system(size: 10, weight: .semibold)) }.frame(maxWidth: .infinity).padding(.vertical, 9).background(mood == face ? Brand.green.opacity(0.14) : Brand.surface).overlay(RoundedRectangle(cornerRadius: 12).stroke(mood == face ? Brand.green : Brand.line)).clipShape(RoundedRectangle(cornerRadius: 12)) }.buttonStyle(.plain).foregroundStyle(Brand.ink) } } }
                HStack(spacing: 10) {
                    MomMetricButton(icon: "drop.fill", title: "SU", value: "\(water * 250) ml", caption: "+ 250 ml") { store.addEvent("WATER", detail: "250 ml") }
                    MomMetricButton(icon: "bed.double.fill", title: "UYKU", value: momSleep ?? "—", caption: "Düzenle") { sleep = true }
                    MomMetricButton(icon: "pills.fill", title: "VİTAMİN", value: vitaminDone ? "Alındı" : "Bekliyor", caption: "Değiştir") { store.setCare("mom_vit", done: !vitaminDone) }
                }
                VStack(alignment: .leading, spacing: 10) { HStack { Text("Duygu durumu taraması").font(.title3.bold()); Spacer(); Text("EPDS · 10 soru").font(.caption).foregroundStyle(Brand.muted) }; Text("Sonuç bir tanı değildir. Doğum sonrası dönemde nasıl hissettiğinizi fark etmenize yardımcı olur.").foregroundStyle(Brand.muted); Button("Taramayı başlat") { epds = true }.buttonStyle(.borderedProminent).tint(Brand.green); Text("Kendinize zarar verme düşünceniz varsa yalnız kalmayın ve şimdi 112’yi arayın.").font(.footnote).foregroundStyle(.red) }.padding(18).background(Brand.surface).clipShape(RoundedRectangle(cornerRadius: 17))
                SectionTitle("Emzirme ve süt stoğu")
                HStack { VStack(alignment: .leading) { Text("Bugünkü sağım").font(.headline); Text("\(pumpCount) kez · \(pumpedMl) ml").foregroundStyle(Brand.muted) }; Spacer(); Button("Sağım ekle") { pump = true }.buttonStyle(.bordered).tint(Brand.green) }
                HStack { Text("Süt stoğu").font(.headline); Spacer(); Text("Toplam \(totalMilk) ml").foregroundStyle(Brand.muted); Button { milk = true } label: { Image(systemName: "plus.circle.fill") }.foregroundStyle(Brand.green) }
                ForEach(store.state?.milkBags ?? [], id: \.id) { bag in HStack { Image(systemName: bag.location == "FREEZER" ? "snowflake" : "refrigerator.fill").foregroundStyle(Brand.blue); VStack(alignment: .leading) { Text("\(bag.ml) ml").font(.headline); Text("\(bag.location == "FREEZER" ? "Dondurucu" : "Buzdolabı") · \(bag.storedAt)").font(.caption).foregroundStyle(Brand.muted) }; Spacer(); Button("Kullan") { useBag = MilkBagTarget(bag: bag) }.buttonStyle(.bordered).tint(Brand.green) }.padding(.vertical, 5); Divider() }
                SectionTitle("Döngü ve toparlanma")
                HStack { Button("Regl başladı") { store.addEvent("PERIOD", detail: "Regl başladı") }; Button("Regl bitti") { store.addEvent("PERIOD", detail: "Regl bitti") } }.buttonStyle(.bordered).tint(Brand.berry)
            }.padding(.horizontal, 20).padding(.top, 12).padding(.bottom, 30) }.background(Brand.cream).toolbar(.hidden, for: .navigationBar)
        }.sheet(isPresented: $epds) { EpdsSheet(store: store) }.sheet(isPresented: $milk) { MilkBagSheet(store: store) }.sheet(item: $moodEntry) { MoodEntrySheet(store: store, mood: $0.value) }.sheet(isPresented: $pump) { PumpEntrySheet(store: store) }.sheet(item: $useBag) { MilkUseSheet(store: store, bag: $0.bag) }.confirmationDialog("Dün gece kaç saat uyudunuz?", isPresented: $sleep) { ForEach(["3 sa-", "4 sa", "5 sa", "6 sa", "7 sa", "8 sa+"], id: \.self) { value in Button(value) { store.addEvent("MOMSLEEP", detail: value) } } }
    }
    private var pumpCount: Int { events.filter { $0.type == "PUMP" }.count }
    private var pumpedMl: Int { events.filter { $0.type == "PUMP" }.compactMap { Int($0.detail?.split(separator: " ").first ?? "") }.reduce(0, +) }
    private var totalMilk: Int64 { (store.state?.milkBags ?? []).reduce(0) { $0 + $1.ml } }
    private var postpartumText: String { guard let birth = Date.isoDay.date(from: baby.birthDate) else { return "Anne sağlığı" }; let week = max(0, Calendar.current.dateComponents([.weekOfYear], from: birth, to: Date()).weekOfYear ?? 0); return "Doğum sonrası \(week). hafta · Yalnızca sizde" }
}

struct MomMetricButton: View {
    let icon: String, title: String, value: String, caption: String, action: () -> Void
    var body: some View { Button(action: action) { VStack(alignment: .leading, spacing: 7) { Label(title, systemImage: icon).font(.caption.bold()).foregroundStyle(Brand.muted); Text(value).font(.headline).foregroundStyle(Brand.ink).lineLimit(1); Text(caption).font(.caption).foregroundStyle(Brand.green) }.padding(13).frame(maxWidth: .infinity, alignment: .leading).background(Brand.surface).overlay(RoundedRectangle(cornerRadius: 14).stroke(Brand.line)).clipShape(RoundedRectangle(cornerRadius: 14)) }.buttonStyle(.plain) }
}

struct MoodSelection: Identifiable { let id = UUID(); let value: String }
struct MilkBagTarget: Identifiable { let bag: IOSMilkBag; var id: Int64 { bag.id } }

struct MoodEntrySheet: View {
    @ObservedObject var store: BabyLogStore
    let mood: String
    @Environment(\.dismiss) private var dismiss
    @State private var factors: Set<String> = []
    @State private var note = ""
    private let options = ["Uyku", "Beslenme", "Ağrı", "Yalnızlık", "Destek", "İş yükü"]
    var body: some View { NavigationStack { Form { Section("Bugünkü ruh hali") { Text(mood).font(.largeTitle) }; Section("Etkileyenler") { ForEach(options, id: \.self) { item in Button { if factors.contains(item) { factors.remove(item) } else { factors.insert(item) } } label: { HStack { Text(item).foregroundStyle(Brand.ink); Spacer(); Image(systemName: factors.contains(item) ? "checkmark.circle.fill" : "circle").foregroundStyle(Brand.green) } } } }; Section { TextField("İsteğe bağlı", text: $note, axis: .vertical).lineLimit(2...5) } header: { Text("Not") } footer: { Label("Bu kayıt yalnızca sizin cihazınızda kalır.", systemImage: "lock.fill") } }.navigationTitle("Ruh hali notu").navigationBarTitleDisplayMode(.inline).toolbar { ToolbarItem(placement: .cancellationAction) { Button("Vazgeç") { dismiss() } }; ToolbarItem(placement: .confirmationAction) { Button("Kaydet") { store.addEvent("MOOD", detail: ([mood] + factors.sorted() + [note.trimmed]).filter { !$0.isEmpty }.joined(separator: " · ")); dismiss() } } } } }
}

struct PumpEntrySheet: View {
    @ObservedObject var store: BabyLogStore
    @Environment(\.dismiss) private var dismiss
    @State private var left = ""
    @State private var right = ""
    @State private var location = "FRIDGE"
    private var total: Int64 { (Int64(left) ?? 0) + (Int64(right) ?? 0) }
    var body: some View { NavigationStack { Form { Section("Sağım") { TextField("Sol (ml)", text: $left).keyboardType(.numberPad); TextField("Sağ (ml)", text: $right).keyboardType(.numberPad) }; Section("Saklama") { Picker("Nereye kaldırıldı?", selection: $location) { Text("Buzdolabı").tag("FRIDGE"); Text("Dondurucu").tag("FREEZER") }.pickerStyle(.segmented); LabeledContent("Stoğa eklenecek", value: "\(total) ml") } }.navigationTitle("Sağım ekle").navigationBarTitleDisplayMode(.inline).toolbar { ToolbarItem(placement: .cancellationAction) { Button("Vazgeç") { dismiss() } }; ToolbarItem(placement: .confirmationAction) { Button("Kaydet") { store.addEvent("PUMP", detail: "Sol \(left.isEmpty ? "0" : left) ml · Sağ \(right.isEmpty ? "0" : right) ml · Toplam \(total) ml"); store.addMilkBag(ml: total, location: location); dismiss() }.disabled(total <= 0) } } } }
}

struct MilkUseSheet: View {
    @ObservedObject var store: BabyLogStore
    let bag: IOSMilkBag
    @Environment(\.dismiss) private var dismiss
    @State private var amount = ""
    @State private var discardRest = false
    private var used: Int64 { min(max(Int64(amount) ?? 0, 0), bag.ml) }
    var body: some View { NavigationStack { Form { Section { Text("En eski süt önce önerilir.").font(.footnote).foregroundStyle(Brand.muted); LabeledContent("Poşette", value: "\(bag.ml) ml"); TextField("Kullanılan miktar (ml)", text: $amount).keyboardType(.numberPad); LabeledContent("Kalan", value: "\(max(0, bag.ml - used)) ml"); Toggle("Kalan sütü dök", isOn: $discardRest) }; Section { Text("Çözündürme ve saklama sürelerinde sağlık profesyonelinizin önerisini esas alın.").font(.footnote).foregroundStyle(Brand.muted) } }.navigationTitle("Stoktan kullan").navigationBarTitleDisplayMode(.inline).toolbar { ToolbarItem(placement: .cancellationAction) { Button("Vazgeç") { dismiss() } }; ToolbarItem(placement: .confirmationAction) { Button("Kullan") { let remaining = bag.ml - used; store.deleteMilkBag(bag.id); if remaining > 0 && !discardRest { store.addMilkBag(ml: remaining, location: bag.location) }; store.addEvent("FEED", detail: "Stoktan \(used) ml anne sütü"); dismiss() }.disabled(used <= 0) } } } }
}

struct MilkBagSheet: View {
    @ObservedObject var store: BabyLogStore
    @Environment(\.dismiss) private var dismiss
    @State private var amount = ""
    @State private var location = "FRIDGE"
    var body: some View { NavigationStack { Form { TextField("Miktar (ml)", text: $amount).keyboardType(.numberPad); Picker("Saklama yeri", selection: $location) { Text("Buzdolabı").tag("FRIDGE"); Text("Dondurucu").tag("FREEZER") }.pickerStyle(.segmented); Text("Saklama süreleri genel rehberliktir; sağlık profesyonelinizin önerisini esas alın.").font(.footnote).foregroundStyle(Brand.muted) }.navigationTitle("Süt stoğu ekle").navigationBarTitleDisplayMode(.inline).toolbar { ToolbarItem(placement: .cancellationAction) { Button("Vazgeç") { dismiss() } }; ToolbarItem(placement: .confirmationAction) { Button("Kaydet") { if let ml = Int64(amount), ml > 0 { store.addMilkBag(ml: ml, location: location); dismiss() } }.disabled((Int64(amount) ?? 0) <= 0) } } }.presentationDetents([.medium]) }
}

struct EpdsSheet: View {
    @ObservedObject var store: BabyLogStore
    @Environment(\.dismiss) private var dismiss
    @State private var index = 0
    @State private var answers: [Int: Int] = [:]
    @State private var result: EpdsDisplayResult?
    private var questions: [IOSEpdsQuestion] { store.state?.epdsQuestions ?? [] }
    var body: some View {
        NavigationStack {
            VStack(alignment: .leading, spacing: 22) {
                ProgressView(value: questions.isEmpty ? 0 : Double(index + 1) / Double(questions.count)).tint(Brand.green)
                if questions.indices.contains(index) {
                    let question = questions[index]
                    Text("Son 7 günü düşünerek yanıtlayın").font(.caption.bold()).foregroundStyle(Brand.muted)
                    Text(question.text).font(.title2.bold()).fixedSize(horizontal: false, vertical: true)
                    VStack(spacing: 10) { ForEach(Array(question.options.enumerated()), id: \.offset) { optionIndex, option in Button { answers[index] = optionIndex } label: { HStack { Text(option.label).foregroundStyle(Brand.ink); Spacer(); Image(systemName: answers[index] == optionIndex ? "checkmark.circle.fill" : "circle").foregroundStyle(Brand.green) }.padding(15).background(Brand.surface).overlay(RoundedRectangle(cornerRadius: 14).stroke(answers[index] == optionIndex ? Brand.green : Brand.line)).clipShape(RoundedRectangle(cornerRadius: 14)) }.buttonStyle(.plain) } }
                    Spacer()
                    Button { advance() } label: { Text(index == questions.count - 1 ? "Sonucu gör" : "Devam et").font(.headline).frame(maxWidth: .infinity).padding(.vertical, 14) }.buttonStyle(.plain).foregroundStyle(.white).background(Brand.green).clipShape(RoundedRectangle(cornerRadius: 14)).disabled(answers[index] == nil).opacity(answers[index] == nil ? 0.45 : 1)
                } else { ProgressView() }
            }.padding(20).background(Brand.cream).navigationTitle("EPDS taraması").navigationBarTitleDisplayMode(.inline).toolbar { ToolbarItem(placement: .cancellationAction) { Button("Kapat") { dismiss() } } }
        }.alert(item: $result) { result in Alert(title: Text(result.title), message: Text(result.message), dismissButton: .default(Text("Tamam")) { dismiss() }) }
    }
    private func advance() {
        guard index < questions.count, answers[index] != nil else { return }
        if index < questions.count - 1 { index += 1; return }
        let total = questions.indices.reduce(0) { partial, questionIndex in guard let selectedIndex = answers[questionIndex], questions[questionIndex].options.indices.contains(selectedIndex) else { return partial }; return partial + Int(questions[questionIndex].options[selectedIndex].score) }
        let q10: Int
        if questions.indices.contains(9), let selected = answers[9], questions[9].options.indices.contains(selected) {
            q10 = Int(questions[9].options[selected].score)
        } else {
            q10 = 0
        }
        store.addEvent("EPDS", detail: String(total))
        result = q10 > 0 ? EpdsDisplayResult(title: "Şimdi destek alın", message: "Kendinize zarar verme düşüncesi işaretlediniz. Lütfen yalnız kalmayın; güvendiğiniz birine ulaşın ve acil destek için 112’yi arayın.") : total >= 13 ? EpdsDisplayResult(title: "Bir uzmanla görüşün", message: "Sonuç yüksek bir zorlanmaya işaret ediyor. Bu bir tanı değildir; aile hekiminiz, kadın doğum uzmanınız veya psikologla görüşmeniz önemlidir.") : total >= 10 ? EpdsDisplayResult(title: "Destek iyi gelebilir", message: "Sonuç olası bir zorlanmaya işaret ediyor. Bir sağlık profesyoneliyle konuşmayı değerlendirin.") : EpdsDisplayResult(title: "Düşük düzey", message: "Sonuç düşük görünüyor. Yine de kendinizi kötü hissederseniz destek istemekten çekinmeyin.")
    }
}

struct EpdsDisplayResult: Identifiable { let id = UUID(); let title: String; let message: String }

