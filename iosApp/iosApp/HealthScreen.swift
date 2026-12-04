import SwiftUI
import Charts
import ComposeApp

enum HealthTab: String, CaseIterable, Identifiable {
    case overview = "Genel", vaccines = "Aşılar", records = "Kayıtlar", doctor = "Doktor", routines = "Rutinler", teeth = "Dişler", development = "Gelişim", report = "Rapor"
    var id: String { rawValue }
}

struct HealthView: View {
    @ObservedObject var store: BabyLogStore
    let baby: IOSBaby
    @State private var tab = HealthTab.overview
    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                VStack(alignment: .leading, spacing: 14) {
                    VStack(alignment: .leading, spacing: 3) { Text("\(baby.name) · Sağlık").font(.system(size: 32, weight: .bold, design: .rounded)); Text("Bakım ve sağlık takibi").foregroundStyle(Brand.muted) }
                    ScrollView(.horizontal, showsIndicators: false) { HStack(spacing: 8) { ForEach(HealthTab.allCases) { item in Button(item.rawValue) { tab = item }.buttonStyle(.plain).font(.subheadline.weight(.semibold)).padding(.horizontal, 15).padding(.vertical, 9).foregroundStyle(tab == item ? Brand.green : Brand.muted).background(tab == item ? Brand.green.opacity(0.12) : .clear).overlay(Capsule().stroke(tab == item ? Brand.green : Brand.line)).clipShape(Capsule()) } } }
                }.padding(.horizontal, 20).padding(.top, 12).padding(.bottom, 16).background(Brand.cream)
                ScrollView { VStack(alignment: .leading, spacing: 18) {
                    switch tab {
                    case .overview: HealthOverview(store: store, baby: baby, tab: $tab)
                    case .vaccines: VaccineList(store: store, baby: baby)
                    case .records: HealthRecords(store: store)
                    case .doctor: DoctorList(store: store)
                    case .routines: CareList(store: store)
                    case .teeth: TeethList(store: store)
                    case .development: DevelopmentList(store: store, baby: baby)
                    case .report: DoctorReportView(store: store)
                    }
                }.padding(20).padding(.bottom, 20) }
            }.background(Brand.cream).toolbar(.hidden, for: .navigationBar)
        }
    }
}

struct HealthOverview: View {
    @ObservedObject var store: BabyLogStore
    let baby: IOSBaby
    @Binding var tab: HealthTab
    private var events: [IOSEvent] { store.state?.events ?? [] }
    var body: some View {
        if let fever = events.first(where: { $0.type == "TEMP" && $0.temperature >= 38 }) {
            VStack(alignment: .leading, spacing: 8) { Label("Yüksek ateş kaydı", systemImage: "exclamationmark.triangle.fill").font(.headline).foregroundStyle(.red); Text("\(fever.detail ?? "") · \(fever.at.timeOnly)"); Text("Bebeğiniz alışılmadık derecede uykuluysa, beslenmeyi reddediyorsa veya nefes almakta zorlanıyorsa doktorunuza ulaşın.").font(.footnote).foregroundStyle(Brand.muted) }.padding(18).background(Color.red.opacity(0.07)).overlay(RoundedRectangle(cornerRadius: 16).stroke(Color.red.opacity(0.4))).clipShape(RoundedRectangle(cornerRadius: 16))
        }
        HealthLink(icon: "syringe.fill", title: "Aşı takvimi", subtitle: vaccineSubtitle) { tab = .vaccines }
        HealthLink(icon: "thermometer.medium", title: "Ateş, belirti ve ilaç", subtitle: "Bugün \(events.filter { ["TEMP", "MED", "SYMPTOM"].contains($0.type) }.count) kayıt") { tab = .records }
        HealthLink(icon: "stethoscope", title: "Doktor notları", subtitle: "\(store.state?.doctorItems.count ?? 0) öğe") { tab = .doctor }
        HealthLink(icon: "checklist", title: "Günlük rutinler", subtitle: "Vitamin ve destekler") { tab = .routines }
        HealthLink(icon: "mouth.fill", title: "Diş takibi", subtitle: "\((store.state?.teeth ?? []).filter { $0.doneDate != nil }.count) / 20 diş") { tab = .teeth }
        HealthLink(icon: "figure.child", title: "Gelişim adımları", subtitle: "\((store.state?.development ?? []).filter { $0.doneDate != nil }.count) tamamlandı") { tab = .development }
        HealthLink(icon: "doc.text.fill", title: "Doktor raporu", subtitle: "CSV veya yazdırılabilir rapor") { tab = .report }
        Text("BabyLog kayıt tutmanıza yardımcı olur; tıbbi tanı veya tedavi önermez. Acil durumda 112’yi arayın.").font(.footnote).foregroundStyle(Brand.muted).padding(.top, 12)
    }
    private var vaccineSubtitle: String { let all = store.state?.vaccines ?? []; return "\(all.filter { $0.doneDate != nil }.count) / \(all.count) tamamlandı" }
}

struct HealthLink: View {
    let icon: String, title: String, subtitle: String, action: () -> Void
    var body: some View { Button(action: action) { HStack(spacing: 14) { Image(systemName: icon).font(.title3).frame(width: 44, height: 44).background(Brand.green.opacity(0.1)).foregroundStyle(Brand.green).clipShape(Circle()); VStack(alignment: .leading, spacing: 3) { Text(title).font(.headline).foregroundStyle(Brand.ink); Text(subtitle).font(.subheadline).foregroundStyle(Brand.muted) }; Spacer(); Image(systemName: "chevron.right").font(.caption.bold()).foregroundStyle(Brand.muted) }.padding(16).background(Brand.surface).clipShape(RoundedRectangle(cornerRadius: 16)) }.buttonStyle(.plain) }
}

struct VaccineList: View {
    @ObservedObject var store: BabyLogStore
    let baby: IOSBaby
    var body: some View {
        let vaccines = store.state?.vaccines ?? []
        VStack(alignment: .leading, spacing: 8) { Text("T.C. Sağlık Bakanlığı çocukluk dönemi takvimi").font(.footnote).foregroundStyle(Brand.muted); ProgressView(value: vaccines.isEmpty ? 0 : Double(vaccines.filter { $0.doneDate != nil }.count) / Double(vaccines.count)).tint(Brand.green) }
        ForEach(vaccines, id: \.key) { vaccine in
            let done = vaccine.doneDate != nil
            let overdue = !done && isOverdue(vaccine.monthDue)
            Button { store.setVaccine(vaccine.key, done: !done) } label: {
                HStack(alignment: .top, spacing: 13) {
                    Image(systemName: done ? "checkmark.circle.fill" : "circle").font(.title3).foregroundStyle(done ? Brand.green : Brand.muted)
                    VStack(alignment: .leading, spacing: 4) { Text(vaccine.name).font(.headline).foregroundStyle(Brand.ink); Text(done ? "Yapıldı · \(vaccine.doneDate ?? "")" : dueText(vaccine.monthDue)).font(.subheadline).foregroundStyle(Brand.muted) }
                    Spacer(); Text(done ? "YAPILDI" : overdue ? "GECİKTİ" : "SIRADA").font(.caption2.bold()).padding(.horizontal, 8).padding(.vertical, 4).foregroundStyle(done ? Brand.green : overdue ? Color.orange : Brand.muted).background((done ? Brand.green : overdue ? Color.orange : Brand.muted).opacity(0.10)).clipShape(Capsule())
                }.padding(.vertical, 8)
            }.buttonStyle(.plain); Divider()
        }
        Text("Takvim bilgilendirme amaçlıdır; geciken veya yaklaşan aşıları aile hekiminizle doğrulayın.").font(.footnote).foregroundStyle(Brand.muted)
    }
    private func dueText(_ month: Int32) -> String { guard let birth = Date.isoDay.date(from: baby.birthDate), let due = Calendar.current.date(byAdding: .month, value: Int(month), to: birth) else { return "\(month). ay" }; return "Planlanan tarih · \(due.formatted(date: .abbreviated, time: .omitted))" }
    private func isOverdue(_ month: Int32) -> Bool { guard let birth = Date.isoDay.date(from: baby.birthDate), let due = Calendar.current.date(byAdding: .month, value: Int(month), to: birth) else { return false }; return due < Calendar.current.startOfDay(for: Date()) }
}

struct HealthRecords: View {
    @ObservedObject var store: BabyLogStore
    @State private var sheet: HealthEntryKind?
    private var healthEvents: [IOSEvent] { (store.state?.events ?? []).filter { ["TEMP", "MED", "SYMPTOM"].contains($0.type) } }
    var body: some View {
        HStack(spacing: 10) { HealthAddButton(title: "Ateş", icon: "thermometer.medium", color: .red) { sheet = .temperature }; HealthAddButton(title: "İlaç", icon: "pills.fill", color: Brand.blue) { sheet = .medicine }; HealthAddButton(title: "Belirti", icon: "bandage.fill", color: .orange) { sheet = .symptom } }
        SectionTitle("Bugünün günlüğü")
        if healthEvents.isEmpty { EmptyOrCount(count: 0, empty: "Bugün sağlık kaydı yok.") }
        ForEach(healthEvents, id: \.id) { event in HStack { Image(systemName: event.type == "TEMP" ? "thermometer.medium" : event.type == "MED" ? "pills.fill" : "bandage.fill").foregroundStyle(event.type == "TEMP" && event.temperature >= 38 ? .red : Brand.green); VStack(alignment: .leading) { Text(event.detail ?? "Kayıt").font(.headline); Text(event.at.timeOnly).font(.caption).foregroundStyle(Brand.muted) }; Spacer(); Button(role: .destructive) { store.deleteEvent(event.id) } label: { Image(systemName: "trash").frame(width: 44, height: 44) }.accessibilityLabel("Sağlık kaydını sil") }.padding(.vertical, 6); Divider() }
        Text("Uygulama ilaç dozu hesaplamaz. Yalnızca doktorunuzun önerdiği ilaç ve dozu kaydedin.").font(.footnote).foregroundStyle(Brand.muted)
            .sheet(item: $sheet) { HealthEntrySheet(store: store, kind: $0) }
    }
}

enum HealthEntryKind: String, Identifiable {
    case temperature, medicine, symptom
    var id: String { rawValue }
    var title: String { switch self { case .temperature: "Ateş ölçümü"; case .medicine: "İlaç kaydı"; case .symptom: "Belirti" } }
}
struct HealthAddButton: View { let title: String, icon: String, color: Color, action: () -> Void; var body: some View { Button(action: action) { VStack(spacing: 8) { Image(systemName: icon).font(.title2); Text(title).font(.caption.bold()) }.frame(maxWidth: .infinity).padding(.vertical, 15).foregroundStyle(color).background(color.opacity(0.09)).clipShape(RoundedRectangle(cornerRadius: 14)) }.buttonStyle(.plain) } }

struct HealthEntrySheet: View {
    @ObservedObject var store: BabyLogStore
    let kind: HealthEntryKind
    @Environment(\.dismiss) private var dismiss
    @State private var value = ""
    @State private var dose = ""
    @State private var symptom = ""
    @State private var location = "Koltuk altı"
    @State private var selectedSymptoms: Set<String> = []
    @State private var remind = false
    @State private var reminderDate = Date().addingTimeInterval(4 * 3600)
    private let symptoms = ["Burun akıntısı", "Öksürük", "Kusma", "İshal", "Döküntü", "İştahsızlık"]
    var body: some View {
        NavigationStack {
            Form {
                switch kind {
                case .temperature:
                    TextField("Örn. 37,4", text: $value).keyboardType(.decimalPad)
                    Picker("Ölçüm yeri", selection: $location) { ForEach(["Koltuk altı", "Kulak", "Alın", "Ağız"], id: \.self) { Text($0).tag($0) } }
                    Section("Eşlik eden belirtiler") { ForEach(symptoms, id: \.self) { item in Button { if selectedSymptoms.contains(item) { selectedSymptoms.remove(item) } else { selectedSymptoms.insert(item) } } label: { HStack { Text(item).foregroundStyle(Brand.ink); Spacer(); Image(systemName: selectedSymptoms.contains(item) ? "checkmark.circle.fill" : "circle").foregroundStyle(Brand.green) } } } }
                    Text("30–45 °C aralığında bir ölçüm girin.").font(.footnote).foregroundStyle(Brand.muted)
                    if (value.number ?? 0) >= 38 { Label("38 °C ve üzerindeki ölçümü bebeğinizin genel durumuyla birlikte değerlendirin; endişeniz varsa doktorunuza ulaşın.", systemImage: "exclamationmark.triangle.fill").font(.footnote).foregroundStyle(.orange) }
                case .medicine:
                    TextField("İlaç adı", text: $value)
                    TextField("Doktorun önerdiği doz", text: $dose)
                    Toggle("Sonraki doz için hatırlat", isOn: $remind)
                    if remind { DatePicker("Hatırlatma", selection: $reminderDate, in: Date()..., displayedComponents: [.date, .hourAndMinute]) }
                    Text("BabyLog doz önermez veya hesaplamaz.").font(.footnote).foregroundStyle(.red)
                case .symptom:
                    Picker("Belirti", selection: $symptom) { Text("Seçin").tag(""); ForEach(symptoms, id: \.self) { Text($0).tag($0) } }
                    TextField("Başka bir belirti", text: $value)
                }
            }.navigationTitle(kind.title).navigationBarTitleDisplayMode(.inline)
                .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Vazgeç") { dismiss() } }; ToolbarItem(placement: .confirmationAction) { Button("Kaydet") { save() }.disabled(!valid) } }
        }.presentationDetents([.medium])
    }
    private var valid: Bool { switch kind { case .temperature: value.number.map { (30...45).contains($0) } ?? false; case .medicine: !value.trimmed.isEmpty; case .symptom: !symptom.isEmpty || !value.trimmed.isEmpty } }
    private func save() {
        switch kind {
        case .temperature: store.addEvent("TEMP", detail: (["\(value.replacingOccurrences(of: ".", with: ",")) °C", location] + selectedSymptoms.sorted()).joined(separator: " · "))
        case .medicine: store.addEvent("MED", detail: [value.trimmed, dose.trimmed].filter { !$0.isEmpty }.joined(separator: " · ")); if remind { scheduleMedicineReminder() }
        case .symptom: store.addEvent("SYMPTOM", detail: value.trimmed.isEmpty ? symptom : value.trimmed)
        }
        dismiss()
    }
    private func scheduleMedicineReminder() { let content = UNMutableNotificationContent(); content.title = "İlaç hatırlatıcısı"; content.body = "\(value.trimmed) için doktorunuzun önerdiği zamanı kontrol edin."; content.sound = .default; let interval = max(1, reminderDate.timeIntervalSinceNow); UNUserNotificationCenter.current().add(UNNotificationRequest(identifier: "medicine-\(UUID().uuidString)", content: content, trigger: UNTimeIntervalNotificationTrigger(timeInterval: interval, repeats: false))) }
}

struct DoctorList: View {
    @ObservedObject var store: BabyLogStore
    @State private var sheet: DoctorEntryKind?
    var body: some View {
        HStack { Button("Randevu ekle") { sheet = .appointment }; Spacer(); Button("Soru ekle") { sheet = .question }; Spacer(); Button("Not ekle") { sheet = .note } }.font(.subheadline.bold()).foregroundStyle(Brand.green)
        let items = store.state?.doctorItems ?? []
        if items.isEmpty { EmptyOrCount(count: 0, empty: "Henüz doktor notu yok.") }
        ForEach(items, id: \.id) { item in HStack(spacing: 12) { if item.kind == "QUESTION" { Button { store.setDoctorItem(item.id, done: !item.done) } label: { Image(systemName: item.done ? "checkmark.circle.fill" : "circle").frame(width: 44, height: 44).foregroundStyle(Brand.green) }.buttonStyle(.plain).accessibilityLabel(item.done ? "Soruyu yapılmadı olarak işaretle" : "Soruyu tamamlandı olarak işaretle") } else { Image(systemName: item.kind == "APPT" ? "calendar" : "note.text").foregroundStyle(Brand.green) }; VStack(alignment: .leading, spacing: 3) { Text(item.text).font(.headline).strikethrough(item.done); Text(item.date).font(.caption).foregroundStyle(Brand.muted) }; Spacer(); Button(role: .destructive) { store.deleteDoctorItem(item.id) } label: { Image(systemName: "trash").frame(width: 44, height: 44) }.accessibilityLabel("Doktor kaydını sil") }.padding(.vertical, 7); Divider() }
        Color.clear.frame(height: 1).sheet(item: $sheet) { DoctorEntrySheet(store: store, kind: $0) }
    }
}

enum DoctorEntryKind: String, Identifiable { case appointment, question, note; var id: String { rawValue }; var title: String { switch self { case .appointment: "Randevu"; case .question: "Doktora soru"; case .note: "Ziyaret notu" } } }
struct DoctorEntrySheet: View {
    @ObservedObject var store: BabyLogStore
    let kind: DoctorEntryKind
    @Environment(\.dismiss) private var dismiss
    @State private var text = ""
    @State private var date = Date()
    var body: some View { NavigationStack { Form { if kind == .appointment { DatePicker("Tarih", selection: $date, displayedComponents: .date) }; TextField(placeholder, text: $text, axis: .vertical).lineLimit(2...5) }.navigationTitle(kind.title).navigationBarTitleDisplayMode(.inline).toolbar { ToolbarItem(placement: .cancellationAction) { Button("Vazgeç") { dismiss() } }; ToolbarItem(placement: .confirmationAction) { Button("Kaydet") { let dbKind = kind == .appointment ? "APPT" : kind == .question ? "QUESTION" : "NOTE"; store.addDoctorItem(kind: dbKind, text: text, date: date); dismiss() }.disabled(text.trimmed.isEmpty) } } }.presentationDetents([.medium]) }
    private var placeholder: String { switch kind { case .appointment: "Kontrol, aşı…"; case .question: "Doktora ne sormak istiyorsunuz?"; case .note: "Doktorun söyledikleri…" } }
}

struct CareList: View {
    @ObservedObject var store: BabyLogStore
    var body: some View {
        Text("Doktorunuzun önerdiği vitamin ve destekleri bugün verdiğinizde işaretleyin.").font(.footnote).foregroundStyle(Brand.muted)
        ForEach((store.state?.careItems ?? []).filter { $0.key != "mom_vit" }, id: \.key) { item in
            let done = item.doneDates.contains(Date().isoDay)
            Button { store.setCare(item.key, done: !done) } label: {
                HStack(spacing: 14) { Text(item.emoji).font(.title2); VStack(alignment: .leading, spacing: 5) { Text(item.name).font(.headline).foregroundStyle(Brand.ink); Text(done ? "Bugün tamamlandı" : "Bugün bekliyor").font(.subheadline).foregroundStyle(Brand.muted) }; Spacer(); Image(systemName: done ? "checkmark.circle.fill" : "circle").font(.title2).foregroundStyle(done ? Brand.green : Brand.muted) }.padding(16).background(Brand.surface).clipShape(RoundedRectangle(cornerRadius: 16))
            }.buttonStyle(.plain)
        }
        Text("Nefes almada güçlük, morarma, nöbet veya uyandırılamama varsa uygulama kaydıyla oyalanmayın; 112’yi arayın.").font(.footnote).foregroundStyle(.red).padding(.top, 8)
    }
}

struct TeethList: View {
    @ObservedObject var store: BabyLogStore
    var body: some View {
        let teeth = store.state?.teeth ?? []
        Text("\(teeth.filter { $0.doneDate != nil }.count) / 20 diş çıktı").font(.title2.bold())
        Text("Çıkan dişe dokunun; tarih otomatik kaydedilir.").font(.footnote).foregroundStyle(Brand.muted)
        VStack(spacing: 18) {
            toothRow(teeth.filter(\.upper).sorted { $0.position < $1.position }, upper: true)
            Divider().padding(.horizontal, 12)
            toothRow(teeth.filter { !$0.upper }.sorted { $0.position < $1.position }, upper: false)
        }.padding(18).background(Brand.surface).clipShape(RoundedRectangle(cornerRadius: 18))
        ForEach(teeth.filter { $0.doneDate != nil }, id: \.key) { tooth in HStack { Image(systemName: "checkmark.circle.fill").foregroundStyle(Brand.green); Text(tooth.name); Spacer(); Text(tooth.doneDate ?? "").font(.caption).foregroundStyle(Brand.muted) }.padding(.vertical, 4) }
    }
    private func toothRow(_ teeth: [IOSTooth], upper: Bool) -> some View {
        HStack(spacing: 6) { ForEach(teeth, id: \.key) { tooth in Button { store.setTooth(tooth.key, done: tooth.doneDate == nil) } label: { RoundedRectangle(cornerRadius: 7).fill(tooth.doneDate == nil ? Brand.line : Brand.berry).frame(width: 24, height: 31).overlay(Image(systemName: tooth.doneDate == nil ? "" : "checkmark").font(.caption.bold()).foregroundStyle(.white)) }.buttonStyle(.plain).accessibilityLabel(tooth.name) } }
    }
}

struct DevelopmentList: View {
    @ObservedObject var store: BabyLogStore
    let baby: IOSBaby
    var body: some View {
        Text("Her bebek kendi hızında gelişir. Bu liste genel bir rehberdir; endişeniz varsa doktorunuza danışın.").font(.footnote).foregroundStyle(Brand.muted)
        ForEach(store.state?.development ?? [], id: \.key) { item in
            let done = item.doneDate != nil
            let current = ageMonths >= Int(item.monthFrom) && ageMonths <= Int(item.monthTo)
            Button { store.setDevelopment(item.key, done: !done) } label: {
                HStack(alignment: .top, spacing: 12) { Image(systemName: done ? "checkmark.circle.fill" : "circle").font(.title3).foregroundStyle(done ? Brand.green : Brand.muted); VStack(alignment: .leading, spacing: 4) { Text(item.text).font(.headline).foregroundStyle(Brand.ink); Text("\(item.monthFrom)–\(item.monthTo) ay" + (current ? " · şu anki dönem" : "") + (item.doneDate.map { " · \($0)" } ?? "")).font(.caption).foregroundStyle(current ? Brand.green : Brand.muted) }; Spacer() }.padding(14).background(current && !done ? Brand.green.opacity(0.07) : Brand.surface).clipShape(RoundedRectangle(cornerRadius: 15))
            }.buttonStyle(.plain)
        }
    }
    private var ageMonths: Int { guard let birth = Date.isoDay.date(from: baby.birthDate) else { return 0 }; return max(0, Calendar.current.dateComponents([.month], from: birth, to: Date()).month ?? 0) }
}

struct DoctorReportView: View {
    @ObservedObject var store: BabyLogStore
    @State private var from = Calendar.current.date(byAdding: .day, value: -7, to: Date()) ?? Date()
    @State private var to = Date()
    @State private var report: IOSDoctorReport?
    @State private var loading = false
    @State private var includeCare = true
    @State private var includeHealth = true
    @State private var includeMom = false
    var body: some View {
        Text("Uyku, beslenme, bez ve sağlık kayıtlarını seçtiğiniz tarih aralığında doktorunuzla paylaşın.").foregroundStyle(Brand.muted)
        DatePicker("Başlangıç", selection: $from, displayedComponents: .date)
        DatePicker("Bitiş", selection: $to, in: from..., displayedComponents: .date)
        VStack(alignment: .leading, spacing: 8) { Text("Rapora dahil edilecekler").font(.headline); Toggle("Bakım kayıtları", isOn: $includeCare); Toggle("Sağlık kayıtları", isOn: $includeHealth); Toggle("Anne bölümü", isOn: $includeMom); Text("Anne bölümü gizlilik nedeniyle varsayılan olarak kapalıdır.").font(.footnote).foregroundStyle(Brand.muted) }.padding(16).background(Brand.surface).clipShape(RoundedRectangle(cornerRadius: 14))
        Button { loading = true; store.createDoctorReport(from: from, to: to) { report = $0; loading = false } } label: { HStack { if loading { ProgressView().tint(.white) }; Text("Raporu hazırla") }.frame(maxWidth: .infinity).padding(.vertical, 11) }.buttonStyle(.borderedProminent).tint(Brand.green).disabled(loading)
        if let report {
            VStack(alignment: .leading, spacing: 8) { Label("Rapor önizlemesi", systemImage: "doc.text.magnifyingglass").font(.headline); Text("\(from.formatted(date: .abbreviated, time: .omitted)) – \(to.formatted(date: .abbreviated, time: .omitted))"); Text([includeCare ? "Bakım" : nil, includeHealth ? "Sağlık" : nil, includeMom ? "Anne" : nil].compactMap { $0 }.joined(separator: " · ")).foregroundStyle(Brand.muted); Text(report.csv.split(separator: "\n").prefix(4).joined(separator: "\n")).font(.caption.monospaced()).lineLimit(5) }.padding(16).frame(maxWidth: .infinity, alignment: .leading).background(Brand.surface).overlay(RoundedRectangle(cornerRadius: 14).stroke(Brand.line)).clipShape(RoundedRectangle(cornerRadius: 14))
            ShareLink(item: report.csv, subject: Text("BabyLog sağlık raporu"), message: Text("Ebeveyn kayıtlarından oluşturulmuştur; tıbbi tanı yerine geçmez.")) { Label("CSV raporunu paylaş", systemImage: "square.and.arrow.up").frame(maxWidth: .infinity).padding(.vertical, 11) }.buttonStyle(.bordered).tint(Brand.green)
            ShareLink(item: report.html, subject: Text("BabyLog yazdırılabilir rapor")) { Label("Yazdırılabilir raporu paylaş", systemImage: "printer").frame(maxWidth: .infinity).padding(.vertical, 11) }.buttonStyle(.bordered).tint(Brand.green)
        }
        Text("Bu rapor ebeveyn kayıtlarından oluşturulur ve tıbbi tanı yerine geçmez.").font(.footnote).foregroundStyle(Brand.muted)
    }
}

