import SwiftUI
import ComposeApp

struct MoreView: View {
    @ObservedObject var store: BabyLogStore
    let baby: IOSBaby
    var body: some View {
        NavigationStack {
            ScrollView { VStack(alignment: .leading, spacing: 22) {
                Text("Diğer").font(.system(size: 34, weight: .bold, design: .rounded)).padding(.top, 12)
                NavigationLink { ProfileEditView(store: store, baby: baby) } label: { BabyHeader(baby: baby, onSelect: {}) }.buttonStyle(.plain)
                MoreSectionView(title: "AİLE") { MoreNavigationRow(icon: "person.crop.circle", title: "Bebek profili", value: baby.name, destination: ProfileEditView(store: store, baby: baby)); MoreNavigationRow(icon: "person.2.fill", title: "Aile ve eşitleme", destination: FamilySyncView(store: store)) }
                MoreSectionView(title: "ARAÇLAR") { MoreNavigationRow(icon: "photo.on.rectangle.angled", title: "Anı defteri", value: "\(store.state?.milestones.count ?? 0)", destination: MemoriesView(store: store)); MoreNavigationRow(icon: "waveform", title: "Uyku sesleri", destination: SleepSoundsView(store: store)); MoreNavigationRow(icon: "sparkles", title: "Asistan", destination: AssistantView(store: store, baby: baby)) }
                MoreSectionView(title: "KİŞİSELLEŞTİRME") { MoreNavigationRow(icon: "bell.fill", title: "Bildirimler", destination: NotificationPreferencesView(store: store, baby: baby)); MoreNavigationRow(icon: "paintbrush.fill", title: "Görünüm", destination: AppearanceView()); MoreNavigationRow(icon: "rectangle.grid.2x2", title: "Ana ekran ve widget", value: "Hazır", destination: WidgetInfoView()) }
                MoreSectionView(title: "VERİ VE GİZLİLİK") { MoreNavigationRow(icon: "externaldrive.fill", title: "Yedekleme ve dışa aktarma", destination: BackupView(store: store)); MoreNavigationRow(icon: "lock.fill", title: "Gizlilik", destination: PrivacySettingsView()) }
                MoreSectionView(title: "YARDIM") { MoreNavigationRow(icon: "questionmark.circle.fill", title: "Yardım", destination: InfoPage(title: "Yardım", paragraphs: ["Kayıt eklemek için Bugün ekranının altındaki hızlı işlemleri kullanın.", "Sağlık bilgileri genel bilgilendirme amaçlıdır; acil durumda 112’yi arayın.", "Verilerinizi korumak için düzenli JSON yedeği alın."])) }
                Text("BabyLog 0.1.0 · iOS SwiftUI").font(.caption).foregroundStyle(Brand.muted)
            }.padding(.horizontal, 20).padding(.bottom, 30) }.background(Brand.cream).toolbar(.hidden, for: .navigationBar)
        }
    }
}

struct MoreSectionView<Content: View>: View {
    let title: String
    @ViewBuilder let content: Content
    var body: some View { VStack(alignment: .leading, spacing: 0) { Text(title).font(.caption.bold()).tracking(0.7).foregroundStyle(Brand.muted).padding(.horizontal, 4).padding(.bottom, 7); VStack(spacing: 0) { content }.background(Brand.surface).clipShape(RoundedRectangle(cornerRadius: 16)) } }
}

struct MoreNavigationRow<Destination: View>: View {
    let icon: String, title: String, value: String
    let destination: Destination
    init(icon: String, title: String, value: String = "", destination: Destination) { self.icon = icon; self.title = title; self.value = value; self.destination = destination }
    var body: some View { NavigationLink(destination: destination) { HStack(spacing: 14) { Image(systemName: icon).frame(width: 24).foregroundStyle(Brand.green); Text(title).foregroundStyle(Brand.ink); Spacer(); if !value.isEmpty { Text(value).font(.subheadline).foregroundStyle(Brand.muted) }; Image(systemName: "chevron.right").font(.caption.bold()).foregroundStyle(Brand.muted) }.padding(16) }.buttonStyle(.plain).overlay(alignment: .bottom) { Divider().padding(.leading, 54) } }
}

struct MoreStaticRow: View {
    let icon: String, title: String, value: String
    var body: some View { HStack(spacing: 14) { Image(systemName: icon).frame(width: 24).foregroundStyle(Brand.green); Text(title); Spacer(); Text(value).font(.subheadline).foregroundStyle(Brand.muted) }.padding(16).overlay(alignment: .bottom) { Divider().padding(.leading, 54) } }
}

