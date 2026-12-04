import SwiftUI
import UserNotifications
import ComposeApp

struct ProfileEditView: View {
    @ObservedObject var store: BabyLogStore
    let baby: IOSBaby
    @Environment(\.dismiss) private var dismiss
    @State private var name: String
    @State private var birthDate: Date
    @State private var gender: String
    init(store: BabyLogStore, baby: IOSBaby) { self.store = store; self.baby = baby; _name = State(initialValue: baby.name); _birthDate = State(initialValue: Date.isoDay.date(from: baby.birthDate) ?? Date()); _gender = State(initialValue: baby.gender ?? "") }
    var body: some View { Form {
        Section { HStack { Spacer(); Circle().fill(Brand.green.opacity(0.13)).frame(width: 88, height: 88).overlay(Text(String(name.prefix(1))).font(.largeTitle.bold()).foregroundStyle(Brand.green)); Spacer() } }
        Section("Profil") { TextField("Bebeğin adı", text: $name); DatePicker("Doğum tarihi", selection: $birthDate, in: ...Date(), displayedComponents: .date); Picker("Cinsiyet", selection: $gender) { Text("Belirtilmedi").tag(""); Text("Kız").tag("GIRL"); Text("Erkek").tag("BOY") }.pickerStyle(.segmented); Text("Cinsiyet yalnızca DSÖ büyüme referansları için kullanılır.").font(.footnote).foregroundStyle(Brand.muted) }
        Section { Button("Değişiklikleri kaydet") { store.saveBaby(name: name, birthDate: birthDate, gender: gender.isEmpty ? nil : gender); dismiss() }.disabled(name.trimmed.isEmpty) }
    }.navigationTitle("Bebek profili").navigationBarTitleDisplayMode(.inline) }
}

struct NotificationPreferencesView: View {
    @ObservedObject var store: BabyLogStore
    let baby: IOSBaby
    @AppStorage("ios_sleep_notifications") private var sleep = true
    @AppStorage("ios_vaccine_notifications") private var vaccine = true
    @AppStorage("ios_quiet_notifications") private var quiet = true
    @AppStorage("family_notifications") private var familyNotifications = true
    @AppStorage("ios_daily_reminder_hour") private var reminderHour = 20
    @AppStorage("ios_daily_reminder_minute") private var reminderMinute = 0
    @State private var status = ""
    private var reminderTime: Binding<Date> { Binding(get: { Calendar.current.date(from: DateComponents(hour: reminderHour, minute: reminderMinute)) ?? Date() }, set: { let parts = Calendar.current.dateComponents([.hour, .minute], from: $0); reminderHour = parts.hour ?? 20; reminderMinute = parts.minute ?? 0; schedule() }) }
    var body: some View { Form {
        Section { Toggle("Günlük bakım hatırlatıcısı", isOn: $sleep); if sleep { DatePicker("Saat", selection: reminderTime, displayedComponents: .hourAndMinute) }; Toggle("Aşı hatırlatmaları", isOn: $vaccine); Toggle("Aile hareketleri", isOn: $familyNotifications); Toggle("Sessiz saatlerde ses kullanma", isOn: $quiet) } header: { Text("Hatırlatmalar") } footer: { Text("Aile hareketleri, eşiniz yeni kayıt eklediğinde veya düzenlediğinde bildirim göstermek için kullanılır.") }
        Section { Button("İzin ver ve planla") { requestAndSchedule() }; if !status.isEmpty { Text(status).font(.footnote).foregroundStyle(Brand.muted) } }
    }.navigationTitle("Bildirimler").navigationBarTitleDisplayMode(.inline)
        .onChange(of: sleep) { _ in schedule() }.onChange(of: vaccine) { _ in schedule() }.onChange(of: quiet) { _ in schedule() }
    }
    private func requestAndSchedule() { UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .badge, .sound]) { granted, _ in Task { @MainActor in status = granted ? "Bildirimler planlandı." : "Bildirim izni kapalı. iOS Ayarları’ndan açabilirsiniz."; if granted { schedule() } } } }
    private func schedule() {
        let center = UNUserNotificationCenter.current()
        center.removePendingNotificationRequests(withIdentifiers: ["daily-care", "next-vaccine"])
        if sleep {
            let content = UNMutableNotificationContent(); content.title = "BabyLog"; content.body = "Bugünün bakım kayıtlarını gözden geçirmek ister misiniz?"; if !quiet { content.sound = .default }
            center.add(UNNotificationRequest(identifier: "daily-care", content: content, trigger: UNCalendarNotificationTrigger(dateMatching: DateComponents(hour: reminderHour, minute: reminderMinute), repeats: true)))
        }
        guard vaccine, let birth = Date.isoDay.date(from: baby.birthDate), let next = store.state?.vaccines.filter({ $0.doneDate == nil }).sorted(by: { $0.monthDue < $1.monthDue }).first, let due = Calendar.current.date(byAdding: .month, value: Int(next.monthDue), to: birth), due > Date() else { return }
        let content = UNMutableNotificationContent(); content.title = "Aşı hatırlatması"; content.body = "\(next.name) için planlanan tarih yaklaşıyor."; if !quiet { content.sound = .default }
        let remind = Calendar.current.date(byAdding: .day, value: -1, to: due) ?? due
        var parts = Calendar.current.dateComponents([.year, .month, .day], from: remind); parts.hour = 9
        center.add(UNNotificationRequest(identifier: "next-vaccine", content: content, trigger: UNCalendarNotificationTrigger(dateMatching: parts, repeats: false)))
    }
}

struct AppearanceView: View {
    @AppStorage("appearance_theme") private var theme = "light"
    var body: some View { Form { Section { Picker("Tema", selection: $theme) { Label("Aydınlık", systemImage: "sun.max.fill").tag("light"); Label("Gece", systemImage: "moon.fill").tag("dark") }.pickerStyle(.inline) } header: { Text("Görünüm") } footer: { Text("Tema yalnızca buradaki seçiminizle değişir; telefonun sistem görünümünü otomatik izlemez.") } }.navigationTitle("Görünüm").navigationBarTitleDisplayMode(.inline) }
}

struct PrivacySettingsView: View {
    @AppStorage("privacy_mom_lock") private var momLock = false
    @AppStorage("privacy_app_lock") private var appLock = false
    @AppStorage("privacy_analytics") private var analytics = false
    @AppStorage("privacy_assistant_access") private var assistantAccess = true
    var body: some View { Form {
        Section { Toggle("Anne bölümünü kilitle", isOn: $momLock); Toggle("Uygulamayı kilitle", isOn: $appLock) } header: { Text("Kilit") } footer: { Text("Etkin olduğunda Face ID, Touch ID veya cihaz parolası kullanılır.") }
        Section { Toggle("Kullanım istatistikleri", isOn: $analytics); Toggle("Asistan kayıtlarımı kullansın", isOn: $assistantAccess) } header: { Text("Paylaşım") } footer: { Text("Kullanım istatistikleri kayıt içeriğini kapsamaz. Asistan verileri yalnızca soru sorduğunuzda kullanır.") }
        Section("Verilerim") { Label("Tüm verileri dışa aktar", systemImage: "square.and.arrow.up"); Label("Gizlilik politikası", systemImage: "doc.text") }
        Section { Button("Hesabı ve tüm verileri sil", role: .destructive) {} } footer: { Text("Silme talebi 30 gün içinde geri alınabilir; ardından kalıcıdır.") }
    }.navigationTitle("Gizlilik ve kilit").navigationBarTitleDisplayMode(.inline) }
}

struct WidgetInfoView: View {
    var body: some View { List {
        Section { VStack(alignment: .leading, spacing: 14) { Image(systemName: "rectangle.grid.2x2.fill").font(.system(size: 42)).foregroundStyle(Brand.green); Text("BabyLog widget’ı hazır").font(.title2.bold()); Text("Ana ekranda son bakım kaydını görebilir; Beslenme, Bez ve Uyku kayıtlarını tek dokunuşla açabilirsiniz.").foregroundStyle(Brand.muted) }.padding(.vertical, 12) }
        Section("Ana ekrana ekleme") { Label("Ana ekranda boş bir alana basılı tutun", systemImage: "hand.tap"); Label("Sol üstteki + düğmesine dokunun", systemImage: "plus.circle"); Label("BabyLog’u arayıp boyutu seçin", systemImage: "magnifyingglass") }
    }.navigationTitle("Ana ekran ve widget").navigationBarTitleDisplayMode(.inline) }
}

