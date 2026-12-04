import SwiftUI
import ComposeApp

struct AssistantView: View {
    @ObservedObject var store: BabyLogStore
    let baby: IOSBaby
    @State private var apiKey: String?
    @State private var keyInput = ""
    @State private var question = ""
    @State private var answer: String?
    @State private var loading = false
    private let presets = ["Uyku düzeni nasıl gidiyor?", "Beslenmesi yeterli mi?", "Bu yaşta neler beklemeliyim?"]
    var body: some View { Form {
        Section { Label("Yanıtlar tıbbi tanı veya doktor önerisi değildir. Acil durumda 112’yi arayın.", systemImage: "cross.case.fill").foregroundStyle(.red) }
        if apiKey == nil {
            Section("Tek seferlik kurulum") { Text("Google AI Studio’dan ücretsiz Gemini API anahtarı oluşturun. Anahtar yalnızca bu cihazda saklanır."); SecureField("API anahtarı (AIza…)", text: $keyInput).textInputAutocapitalization(.never); Button("Kaydet ve başla") { let key = keyInput.trimmed; guard !key.isEmpty else { return }; store.saveAssistantKey(key) { apiKey = key } } }
        } else {
            Section("Hazır sorular") { ForEach(presets, id: \.self) { preset in Button(preset) { ask(preset) } } }
            Section("\(baby.name) için sor") { TextField("Sorunuzu yazın", text: $question, axis: .vertical); Button { ask(question) } label: { HStack { if loading { ProgressView() }; Text("Kayıtlara göre yanıtla") } }.disabled(question.trimmed.isEmpty || loading) }
            if let answer { Section("Asistan yanıtı") { Text(answer).textSelection(.enabled); Text("Kaynak: Son 7 günün bakım, uyku, beslenme ve büyüme kayıtları").font(.caption).foregroundStyle(Brand.muted); Button("Doktor sorularına ekle") { store.addDoctorItem(kind: "QUESTION", text: question.trimmed.isEmpty ? "Asistan yanıtını doktorla değerlendirin: \(answer)" : question) } } }
            Section { Button("API anahtarını kaldır", role: .destructive) { store.saveAssistantKey("") { apiKey = nil; keyInput = "" } } }
        }
    }.navigationTitle("Asistan").navigationBarTitleDisplayMode(.inline).task { store.assistantKey { apiKey = $0 } } }
    private func ask(_ text: String) { loading = true; answer = nil; store.askAssistant(text) { answer = $0; loading = false } }
}

