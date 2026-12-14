import SwiftUI
import UniformTypeIdentifiers
import ComposeApp

struct BackupView: View {
    @ObservedObject var store: BabyLogStore
    @State private var json: String?
    @State private var loading = false
    @State private var importing = false
    @State private var pendingImport: String?
    @State private var confirmImport = false
    @State private var message: String?
    @AppStorage("automatic_backup") private var automaticBackup = false
    @AppStorage("last_backup_date") private var lastBackup = "Henüz yedek alınmadı"
    var body: some View { Form {
        Section { Text("Tüm bebek, bakım, sağlık, büyüme ve anı fotoğraflarını tek bir JSON yedeği olarak dışa aktarın."); LabeledContent("Son yedek", value: lastBackup); Toggle("Otomatik yedeklemeyi hatırlat", isOn: $automaticBackup); Text("JSON yedek dosyasının kendisi parola ile şifrelenmez; paylaşırken güvenli bir hedef seçin.").font(.footnote).foregroundStyle(Brand.muted) }
        Section { Button { loading = true; store.exportBackup { json = $0; loading = false; if $0 != nil { lastBackup = Date().formatted(date: .abbreviated, time: .shortened) } } } label: { HStack { if loading { ProgressView() }; Text("Yedeği hazırla") } }.disabled(loading); if loading { ProgressView().tint(Brand.green) }; if let json { ShareLink(item: json, subject: Text("BabyLog JSON yedeği")) { Label("Yedeği paylaş", systemImage: "square.and.arrow.up") } } }
        Section("Geri yükleme") { Button("JSON yedeği seç") { importing = true }; Text("Yedekteki kayıtlar mevcut kayıtlarla birleştirilir; cihazdaki kayıtlar silinmez.").font(.footnote).foregroundStyle(Brand.muted) }
        if let message { Section { Text(message).foregroundStyle(Brand.green) } }
    }.navigationTitle("Veri ve yedekleme").navigationBarTitleDisplayMode(.inline)
        .fileImporter(isPresented: $importing, allowedContentTypes: [.json]) { result in
            do { let url = try result.get(); let access = url.startAccessingSecurityScopedResource(); defer { if access { url.stopAccessingSecurityScopedResource() } }; let data = try Data(contentsOf: url); guard data.count <= 25_000_000 else { throw BackupImportError.tooLarge }; let value = try JSONSerialization.jsonObject(with: data); guard value is [String: Any] else { throw BackupImportError.invalid }; pendingImport = String(decoding: data, as: UTF8.self); confirmImport = true } catch { store.error = "Yedek dosyası okunamadı: \(error.localizedDescription)" }
        }
        .confirmationDialog("Yedek birleştirilsin mi?", isPresented: $confirmImport, titleVisibility: .visible) {
            Button("Birleştir ve geri yükle") { guard let pendingImport else { return }; loading = true; store.importBackup(pendingImport) { count in loading = false; self.pendingImport = nil; if let count { message = "\(count) kayıt geri yüklendi." } } }
            Button("Vazgeç", role: .cancel) { pendingImport = nil }
        } message: { Text("Aynı kimliğe sahip kayıtlar yinelenmez; mevcut kayıtlar korunur.") }
    }
}

enum BackupImportError: LocalizedError { case tooLarge, invalid; var errorDescription: String? { switch self { case .tooLarge: "Dosya 25 MB sınırını aşıyor."; case .invalid: "Dosya geçerli bir JSON nesnesi değil." } } }

struct FamilySyncView: View {
    @ObservedObject var store: BabyLogStore
    @State private var url = ""
    @State private var key = ""
    @State private var invite = ""
    @State private var code: String?
    @State private var busy = false
    @State private var status: String?
    @State private var role = "Ebeveyn"
    var body: some View {
        Form {
            Section { Text("Siz ve eşiniz aynı kayıtları iki telefondan görebilirsiniz. Bu özellik ücretsiz bir Supabase projesi kullanır.") }
            if let code {
                Section("Bağlı aile") { Text(code).font(.title.monospaced().bold()).foregroundStyle(Brand.green); Label("Eşitleme etkin", systemImage: "checkmark.circle.fill").foregroundStyle(Brand.green); Text("Anne bölümünü yalnızca kendi telefonunuzda tutmak için Anne sekmesinin üstündeki “değiştir”e dokunun.").font(.footnote).foregroundStyle(Brand.muted); Button("Şimdi eşitle") { run { done in store.syncFamily { changed in done(changed ? "Yeni kayıtlar eşitlendi." : "Her şey güncel.") } } }; Button("Bağlantıyı kaldır", role: .destructive) { busy = true; store.disconnectFamily { self.code = nil; busy = false } } }
            } else {
                Section("Supabase bağlantısı") { TextField("https://….supabase.co", text: $url).textInputAutocapitalization(.never).keyboardType(.URL); SecureField("Anonim API anahtarı", text: $key) }
                Section("Davet rolü") { Picker("Rol", selection: $role) { Text("Ebeveyn").tag("Ebeveyn"); Text("Bakıcı").tag("Bakıcı"); Text("Görüntüleme").tag("Görüntüleme") }.pickerStyle(.segmented); Text("Davet bağlantısı tek kullanımlıktır ve 48 saat geçerlidir.").font(.footnote).foregroundStyle(Brand.muted); Button("Yeni aile ve davet oluştur") { run { done in store.createFamily(url: url, key: key) { value in if let value { code = value }; done(value == nil ? nil : "\(role) daveti oluşturuldu · 48 saat geçerli.") } } }.disabled(url.trimmed.isEmpty || key.trimmed.isEmpty || busy) }
                Section("Aileye katıl") { TextField("6 haneli davet kodu", text: $invite).textInputAutocapitalization(.characters).onChange(of: invite) { invite = String($0.uppercased().filter { $0.isLetter || $0.isNumber }.prefix(6)) }; Button("Koda katıl") { run { done in store.joinFamily(url: url, key: key, code: invite) { value in if let value { code = value }; done(value == nil ? nil : "Aileye katıldınız.") } } }.disabled(url.trimmed.isEmpty || key.trimmed.isEmpty || invite.count != 6 || busy) }
            }
            if busy { Section { ProgressView() } }
            if let status { Section { Text(status).foregroundStyle(Brand.green) } }
            Section { Text("Supabase URL ve anonim anahtar bu cihazda saklanır. Service-role anahtarı kullanmayın.").font(.footnote).foregroundStyle(Brand.muted) }
        }.navigationTitle("Aile eşitleme").navigationBarTitleDisplayMode(.inline).task { store.familyCode { code = $0 } }
    }
    private func run(_ operation: (@escaping (String?) -> Void) -> Void) { busy = true; status = nil; operation { message in Task { @MainActor in busy = false; status = message } } }
}
