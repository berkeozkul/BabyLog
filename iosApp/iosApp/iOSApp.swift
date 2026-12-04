import SwiftUI
import ComposeApp

@main
struct iOSApp: App {
    // Keeps widget data in sync with the shared database.
    @StateObject private var store = BabyLogStore()

    var body: some Scene {
        WindowGroup {
            ZStack {
                Color(red: 0x3A / 255, green: 0x59 / 255, blue: 0x4A / 255).ignoresSafeArea()
                ComposeRootView().ignoresSafeArea(.all)
            }
                .onOpenURL { store.handleDeepLink($0) }
        }
    }
}

/// Hosts the shared Compose UI so iOS and Android show identical screens.
struct ComposeRootView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        let vc = MainViewControllerKt.MainViewController()
        vc.view.backgroundColor = UIColor(red: 0x3A / 255, green: 0x59 / 255, blue: 0x4A / 255, alpha: 1)
        return vc
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
