import SwiftUI
import ComposeApp

@main
struct iOSApp: App {
    // Keeps widget data in sync with the shared database.
    @StateObject private var store = BabyLogStore()

    var body: some Scene {
        WindowGroup {
            ComposeRootView()
                .ignoresSafeArea()
                .onOpenURL { store.handleDeepLink($0) }
        }
    }
}

/// Hosts the shared Compose UI so iOS and Android show identical screens.
struct ComposeRootView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
