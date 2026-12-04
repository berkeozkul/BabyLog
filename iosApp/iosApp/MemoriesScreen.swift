import SwiftUI
import UIKit
import PhotosUI
import ComposeApp

struct MemoriesView: View {
    @ObservedObject var store: BabyLogStore
    @State private var adding = false
    @State private var mode = "Tümü"
    private var memories: [IOSMilestone] { store.state?.milestones ?? [] }
    private var visibleMemories: [IOSMilestone] { mode == "İlkler" ? memories.filter { $0.title.localizedCaseInsensitiveContains("ilk") } : memories }
    var body: some View {
        ScrollView {
            LazyVStack(spacing: 14) {
                Picker("Görünüm", selection: $mode) { Text("Tümü").tag("Tümü"); Text("İlkler").tag("İlkler"); Text("Aylık").tag("Aylık") }.pickerStyle(.segmented)
                if memories.isEmpty {
                    VStack(spacing: 12) { Image(systemName: "photo.on.rectangle.angled").font(.system(size: 38)).foregroundStyle(Brand.green); Text("İlk anınızı saklayın").font(.title3.bold()); Text("İlk gülümseme, ilk diş veya ilk adım… Fotoğrafı ve küçük notuyla burada kalsın.").multilineTextAlignment(.center).foregroundStyle(Brand.muted) }.padding(28).background(Brand.surface).clipShape(RoundedRectangle(cornerRadius: 20))
                }
                if mode == "Aylık" {
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 4), count: 3), spacing: 4) {
                        ForEach(visibleMemories, id: \.id) { memory in
                            ZStack(alignment: .bottomLeading) {
                                if let path = memory.photoPath, let image = UIImage(contentsOfFile: path) { Image(uiImage: image).resizable().scaledToFill() } else { Brand.green.opacity(0.16) }
                                Text(memory.title).font(.caption2.bold()).lineLimit(2).padding(6).frame(maxWidth: .infinity, alignment: .leading).background(.ultraThinMaterial)
                            }.aspectRatio(1, contentMode: .fit).clipShape(RoundedRectangle(cornerRadius: 7))
                        }
                    }
                } else { ForEach(visibleMemories, id: \.id) { memory in
                    VStack(alignment: .leading, spacing: 0) {
                        if let path = memory.photoPath, let image = UIImage(contentsOfFile: path) { Image(uiImage: image).resizable().scaledToFill().frame(maxWidth: .infinity).frame(height: 210).clipped() }
                        HStack(alignment: .top) { VStack(alignment: .leading, spacing: 5) { Text(memory.title).font(.headline); Text(memory.date + ((memory.note?.isEmpty == false) ? " · \(memory.note!)" : "")).font(.subheadline).foregroundStyle(Brand.muted) }; Spacer(); Button(role: .destructive) { store.deleteMilestone(memory.id) } label: { Image(systemName: "trash").frame(width: 44, height: 44) }.accessibilityLabel("Anıyı sil") }
                            .padding(16)
                    }.background(Brand.surface).clipShape(RoundedRectangle(cornerRadius: 20))
                } }
            }.padding(20)
        }.background(Brand.cream).navigationTitle("Anı defteri").navigationBarTitleDisplayMode(.inline)
            .toolbar { Button { adding = true } label: { Image(systemName: "plus") }.accessibilityLabel("Yeni anı ekle") }
            .sheet(isPresented: $adding) { AddMemorySheet(store: store) }
    }
}

struct AddMemorySheet: View {
    @ObservedObject var store: BabyLogStore
    @Environment(\.dismiss) private var dismiss
    @State private var title = ""
    @State private var note = ""
    @State private var date = Date()
    @State private var photo: PhotosPickerItem?
    @State private var preview: UIImage?
    @State private var imageData: Data?
    private let presets = ["😊 İlk gülümseme", "🔄 İlk dönme", "🪑 İlk oturma", "🦷 İlk diş", "🥣 İlk ek gıda", "🐾 İlk adım", "🗣 İlk kelime", "🎂 İlk yaş günü"]
    var body: some View { NavigationStack { Form {
        Section("Anı") { Picker("Hazır başlık", selection: $title) { Text("Seçin").tag(""); ForEach(presets, id: \.self) { Text($0).tag($0) } }; TextField("Başlık", text: $title); DatePicker("Tarih", selection: $date, in: ...Date(), displayedComponents: .date); TextField("Kısa bir not", text: $note, axis: .vertical) }
        Section("Fotoğraf") { PhotosPicker(selection: $photo, matching: .images) { Label(preview == nil ? "Fotoğraf seç" : "Fotoğrafı değiştir", systemImage: "photo") }; if let preview { Image(uiImage: preview).resizable().scaledToFit().frame(maxHeight: 240).clipShape(RoundedRectangle(cornerRadius: 14)) } }
    }.navigationTitle("Yeni anı").navigationBarTitleDisplayMode(.inline)
        .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Vazgeç") { dismiss() } }; ToolbarItem(placement: .confirmationAction) { Button("Kaydet") { save() }.disabled(title.trimmed.isEmpty) } }
        .onChange(of: photo) { item in Task { guard let data = try? await item?.loadTransferable(type: Data.self), let image = UIImage(data: data) else { return }; await MainActor.run { imageData = data; preview = image } } }
    } }
    private func save() {
        var path: String?
        if imageData != nil, let compressed = preview?.jpegData(compressionQuality: 0.78) { do { let folder = try FileManager.default.url(for: .applicationSupportDirectory, in: .userDomainMask, appropriateFor: nil, create: true).appendingPathComponent("Memories", isDirectory: true); try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true); let file = folder.appendingPathComponent(UUID().uuidString + ".jpg"); try compressed.write(to: file, options: .atomic); path = file.path } catch { store.error = "Fotoğraf kaydedilemedi: \(error.localizedDescription)"; return } }
        store.addMilestone(title: title, date: date, note: note.trimmed.isEmpty ? nil : note, photoPath: path); dismiss()
    }
}

