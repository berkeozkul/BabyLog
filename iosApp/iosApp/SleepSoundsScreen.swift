import SwiftUI
import ComposeApp

struct SleepSoundsView: View {
    @ObservedObject var store: BabyLogStore
    @State private var selected: String?
    @State private var minutes: Int32 = 30
    @State private var volume = 0.25
    private let sounds = [("WHITE", "Beyaz gürültü", "waveform", "Dengeli ve sabit"), ("VACUUM", "Vantilatör", "fan.fill", "Sürekli hava sesi"), ("PINK", "Yağmur", "cloud.rain.fill", "Yumuşak yağmur hissi"), ("WHITE", "Kalp atışı", "heart.fill", "Düzenli ve sakin"), ("PINK", "Ninni (enstrümantal)", "music.note", "Yumuşak uyku ritmi"), ("VACUUM", "Okyanus", "water.waves", "Kesintisiz dalga uğultusu")]
    var body: some View { Form {
        if let selected { Section("Çalıyor") { HStack { Image(systemName: "speaker.wave.2.fill"); Text(sounds.first(where: { $0.0 == selected })?.1 ?? "Uyku sesi").font(.headline); Spacer(); Button("Durdur", role: .destructive) { store.stopNoise(); self.selected = nil } } } }
        Section { Text("Bebeğinizin uyku rutininde kullanabileceğiniz kesintisiz, cihazda üretilen sesler."); HStack { Image(systemName: "speaker.fill"); Slider(value: $volume, in: 0...0.5); Image(systemName: "speaker.wave.2.fill") } } footer: { Text("Ses düzeyini düşük tutun ve telefonu beşikten en az 2 metre uzakta konumlandırın.") }
        Section("Kapanma süresi") { Picker("Süre", selection: $minutes) { Text("Süresiz").tag(Int32(0)); Text("15 dk").tag(Int32(15)); Text("30 dk").tag(Int32(30)); Text("60 dk").tag(Int32(60)) }.pickerStyle(.segmented) }
        Section("Sesler") { ForEach(sounds, id: \.0) { sound in Button { selected = sound.0; store.playNoise(sound.0, minutes: minutes) } label: { HStack(spacing: 14) { Image(systemName: sound.2).frame(width: 30).foregroundStyle(Brand.green); VStack(alignment: .leading) { Text(sound.1).foregroundStyle(Brand.ink); Text(sound.3).font(.caption).foregroundStyle(Brand.muted) }; Spacer(); if selected == sound.0 { Image(systemName: "speaker.wave.2.fill").foregroundStyle(Brand.green) } } } } }
    }.navigationTitle("Uyku sesleri").navigationBarTitleDisplayMode(.inline).preferredColorScheme(.dark).onDisappear { store.stopNoise() } }
}

