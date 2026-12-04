import SwiftUI
import UIKit
import Charts
import UserNotifications
import UniformTypeIdentifiers
import PhotosUI
import WidgetKit
import ComposeApp
import SQLite3

enum Brand {
    static let ink = Color(light: 0x202522, dark: 0xE7ECE8)
    static let muted = Color(light: 0x5D655F, dark: 0xA9B3AD)
    static let green = Color(light: 0x2E6F68, dark: 0x79B7AD)
    static let darkGreen = Color(rgb: 0x3A594A)
    static let cream = Color(light: 0xF7F5F0, dark: 0x0B0F10)
    static let surface = Color(light: 0xFFFCF7, dark: 0x121819)
    static let elevated = Color(light: 0xF0EEE8, dark: 0x192122)
    static let line = Color(light: 0xD8DCD5, dark: 0x34403D)
    static let blue = Color(light: 0x4A5A8C, dark: 0x9FAEDC)
    static let berry = Color(light: 0x7D4A6E, dark: 0xD0A0C4)
    static let olive = Color(light: 0x6B6F3A, dark: 0xB7BC84)
}

@MainActor
struct ContentView: View {
    @StateObject private var store = BabyLogStore()
    @AppStorage("appearance_theme") private var appearanceTheme = "light"

    var body: some View {
        ZStack {
            Brand.cream.ignoresSafeArea()
            if store.showSplash { SplashView() }
            else if let baby = store.state?.baby { MainTabs(store: store, baby: baby).transition(.opacity) }
            else if store.state != nil { OnboardingView(store: store).transition(.opacity) }
            else { ProgressView().tint(Brand.green) }
        }
        .preferredColorScheme(store.showSplash || appearanceTheme == "dark" ? .dark : .light)
        .statusBarHidden(store.showSplash)
        .onOpenURL { store.handleDeepLink($0) }
        .alert("Bir şey ters gitti", isPresented: Binding(get: { store.error != nil }, set: { if !$0 { store.error = nil } })) {
            Button("Tamam", role: .cancel) {}
        } message: { Text(store.error ?? "") }
    }
}

private struct SplashView: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var appeared = false
    var body: some View {
        ZStack {
            Brand.darkGreen.ignoresSafeArea()
            VStack(spacing: 12) {
                Image("BabyLogLogo")
                    .resizable()
                    .scaledToFit()
                    .frame(width: 219, height: 219)
                    .frame(width: 270, height: 270)
                    .accessibilityHidden(true)
                    .rotationEffect(.degrees(appeared || reduceMotion ? 0 : 7), anchor: UnitPoint(x: 0.5, y: 0.92))
                    .scaleEffect(appeared || reduceMotion ? 1 : 0.94)
                    .opacity(appeared || reduceMotion ? 1 : 0)
                HStack(spacing: 0) { Text("Baby").fontWeight(.bold); Text("Log").fontWeight(.regular) }
                    .font(.system(size: 34)).tracking(-0.68).foregroundStyle(Color(rgb: 0xF3EEE5))
                    .offset(y: appeared || reduceMotion ? 0 : 8).opacity(appeared || reduceMotion ? 1 : 0)
            }
        }.accessibilityElement(children: .combine).accessibilityLabel("BabyLog açılıyor")
            .onAppear { guard !reduceMotion else { appeared = true; return }; withAnimation(.spring(response: 0.7, dampingFraction: 0.82)) { appeared = true } }
    }
}

private struct OnboardingView: View {
    @ObservedObject var store: BabyLogStore
    @State private var name = ""
    @State private var birthDate = Date()

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 28) {
                Spacer(minLength: 52)
                Image(systemName: "heart.fill").font(.system(size: 42)).foregroundStyle(Brand.green)
                VStack(alignment: .leading, spacing: 10) {
                    Text("Merhaba").font(.system(size: 38, weight: .bold, design: .rounded)).foregroundStyle(Brand.ink)
                    Text("Bebeğinizi ekleyin; günlük bakım kayıtlarını birlikte tutmaya başlayalım.").font(.title3).foregroundStyle(Brand.muted).fixedSize(horizontal: false, vertical: true)
                }
                VStack(alignment: .leading, spacing: 18) {
                    LabeledContent("Bebeğinizin adı") { TextField("Örn. Bertuğ", text: $name).multilineTextAlignment(.trailing) }
                    Divider()
                    DatePicker("Doğum tarihi", selection: $birthDate, in: ...Date(), displayedComponents: .date)
                }.padding(20).background(Brand.surface).clipShape(RoundedRectangle(cornerRadius: 18))
                Button { store.saveBaby(name: name, birthDate: birthDate) } label: {
                    Text("Devam et").font(.headline).frame(maxWidth: .infinity).padding(.vertical, 15)
                }.buttonStyle(.plain).foregroundStyle(.white).background(Brand.green).clipShape(RoundedRectangle(cornerRadius: 15))
                    .disabled(name.trimmingCharacters(in: .whitespaces).isEmpty).opacity(name.trimmingCharacters(in: .whitespaces).isEmpty ? 0.45 : 1)
            }.padding(.horizontal, 24)
        }
    }
}

private struct MainTabs: View {
    @ObservedObject var store: BabyLogStore
    let baby: IOSBaby
    var body: some View {
        TabView {
            TodayView(store: store, baby: baby).tabItem { Label("Bugün", systemImage: "sun.max") }
            HealthView(store: store, baby: baby).tabItem { Label("Sağlık", systemImage: "cross.case") }
            MomView(store: store, baby: baby).tabItem { Label("Anne", systemImage: "heart") }
            GrowthView(store: store, baby: baby).tabItem { Label("Büyüme", systemImage: "chart.line.uptrend.xyaxis") }
            MoreView(store: store, baby: baby).tabItem { Label("Diğer", systemImage: "square.grid.2x2") }
        }.tint(Brand.green).toolbarBackground(Brand.cream, for: .tabBar).toolbarBackground(.visible, for: .tabBar)
    }
}


struct InfoPage: View {
    let title: String, paragraphs: [String]
    var body: some View { ScrollView { VStack(alignment: .leading, spacing: 18) { ForEach(paragraphs, id: \.self) { Text($0).font(.body).foregroundStyle(Brand.muted).fixedSize(horizontal: false, vertical: true) } }.padding(20) }.background(Brand.cream).navigationTitle(title).navigationBarTitleDisplayMode(.inline) }
}

struct ScreenContainer<Content: View>: View {
    let title: String, subtitle: String
    @ViewBuilder let content: Content
    var body: some View { NavigationStack { ScrollView { VStack(alignment: .leading, spacing: 20) { VStack(alignment: .leading, spacing: 4) { Text(title).font(.system(size: 34, weight: .bold, design: .rounded)); Text(subtitle).foregroundStyle(Brand.muted) }.padding(.top, 12); content }.padding(.horizontal, 20).padding(.bottom, 30) }.background(Brand.cream).toolbar(.hidden, for: .navigationBar) } }
}

struct FeatureCard: View {
    let icon: String, color: Color, title: String, text: String
    var body: some View { HStack(alignment: .top, spacing: 16) { Image(systemName: icon).font(.title2).frame(width: 46, height: 46).background(color.opacity(0.12)).foregroundStyle(color).clipShape(Circle()); VStack(alignment: .leading, spacing: 5) { Text(title).font(.headline); Text(text).font(.subheadline).foregroundStyle(Brand.muted).fixedSize(horizontal: false, vertical: true) }; Spacer() }.padding(18).background(Brand.surface).clipShape(RoundedRectangle(cornerRadius: 18)) }
}

struct MiniWellbeing: View {
    let icon: String, title: String, value: String
    var body: some View { VStack(alignment: .leading, spacing: 12) { Image(systemName: icon).foregroundStyle(Brand.green); Text(title).font(.caption).foregroundStyle(Brand.muted); Text(value).font(.headline) }.padding(18).frame(maxWidth: .infinity, alignment: .leading).background(Brand.surface).clipShape(RoundedRectangle(cornerRadius: 18)) }
}

struct GrowthMetric: View {
    let label: String, value: String
    var body: some View { VStack(alignment: .leading, spacing: 8) { Text(label.uppercased()).eyebrow(); Text(value).font(.title2.bold()) }.padding(18).frame(maxWidth: .infinity, alignment: .leading).background(Brand.surface).clipShape(RoundedRectangle(cornerRadius: 18)) }
}

struct MoreRow: View {
    let icon: String, title: String
    var body: some View { Button {} label: { HStack(spacing: 14) { Image(systemName: icon).frame(width: 24).foregroundStyle(Brand.green); Text(title).foregroundStyle(Brand.ink); Spacer(); Image(systemName: "chevron.right").font(.caption.bold()).foregroundStyle(Brand.muted) }.padding(17) }.buttonStyle(.plain).overlay(alignment: .bottom) { Divider().padding(.leading, 54) } }
}

struct SectionTitle: View {
    let text: String
    init(_ text: String) { self.text = text }
    var body: some View { Text(text).font(.system(size: 23, weight: .bold, design: .rounded)).padding(.top, 4) }
}

struct EmptyOrCount: View {
    let count: Int, empty: String
    var body: some View { Text(count == 0 ? empty : "\(count) kayıt").foregroundStyle(Brand.muted).frame(maxWidth: .infinity).padding(.vertical, 28).background(Brand.surface).clipShape(RoundedRectangle(cornerRadius: 18)) }
}

struct EventStyle {
    let title: String, icon: String, color: Color
    static func forType(_ type: String) -> EventStyle {
        if type.contains("SLEEP") { return .init(title: "Uyku", icon: "moon.fill", color: Brand.blue) }
        if type == "WAKE" { return .init(title: "Uyandı", icon: "sun.max.fill", color: Brand.green) }
        if type == "DIAPER" { return .init(title: "Bez", icon: "figure.child", color: Brand.olive) }
        if type == "NURSE" { return .init(title: "Emzirme", icon: "heart.fill", color: Brand.berry) }
        if type == "FEED" { return .init(title: "Mama", icon: "drop.fill", color: Brand.berry) }
        if type == "FOOD" { return .init(title: "Ek gıda", icon: "fork.knife", color: Brand.berry) }
        return .init(title: "Bakım", icon: "sparkles", color: Brand.green)
    }
}

extension Text { func eyebrow() -> some View { font(.caption.bold()).foregroundStyle(Brand.muted).tracking(0.5) } }
extension Date {
    static let isoDay: DateFormatter = { let f = DateFormatter(); f.calendar = Calendar(identifier: .gregorian); f.locale = Locale(identifier: "en_US_POSIX"); f.dateFormat = "yyyy-MM-dd"; return f }()
    var isoDay: String { Date.isoDay.string(from: self) }
}
extension String {
    var timeOnly: String { count >= 16 ? String(dropFirst(11).prefix(5)) : self }
    var number: Double? { Double(replacingOccurrences(of: ",", with: ".")) }
    var trimmed: String { trimmingCharacters(in: .whitespacesAndNewlines) }
}

extension Color {
    init(rgb: Int) {
        self.init(red: Double((rgb >> 16) & 0xFF) / 255, green: Double((rgb >> 8) & 0xFF) / 255, blue: Double(rgb & 0xFF) / 255)
    }
    init(light: Int, dark: Int) {
        self.init(UIColor { traits in
            let value = traits.userInterfaceStyle == .dark ? dark : light
            return UIColor(red: CGFloat((value >> 16) & 0xFF) / 255, green: CGFloat((value >> 8) & 0xFF) / 255, blue: CGFloat(value & 0xFF) / 255, alpha: 1)
        })
    }
}

extension IOSEvent {
    var temperature: Double { detail?.replacingOccurrences(of: "°C", with: "").trimmed.number ?? 0 }
}
