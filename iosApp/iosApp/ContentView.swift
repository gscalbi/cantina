import UIKit
import SwiftUI
import SafariServices
import ComposeApp

struct ComposeView: UIViewControllerRepresentable {
    @MainActor
    final class Coordinator {
        weak var controller: UIViewController?
        weak var browser: SFSafariViewController?

        func openCheckout(_ address: String) -> Bool {
            guard let url = URL(string: address),
                  let host = url.host, !host.isEmpty,
                  ["https", "http"].contains(url.scheme ?? ""),
                  let controller, controller.presentedViewController == nil else { return false }
            let browser = SFSafariViewController(url: url)
            self.browser = browser
            controller.present(browser, animated: true)
            return true
        }
    }

    let coordinator: Coordinator

    func makeCoordinator() -> Coordinator { coordinator }

    func makeUIViewController(context: Context) -> UIViewController {
        let coordinator = context.coordinator
        let controller = MainViewControllerKt.MainViewController(openCheckout: { address in
            KotlinBoolean(value: coordinator.openCheckout(address))
        })
        coordinator.controller = controller
        return controller
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

@MainActor
struct ContentView: View {
    @State private var coordinator = ComposeView.Coordinator()

    var body: some View {
        ComposeView(coordinator: coordinator)
            .ignoresSafeArea()
            .onOpenURL { url in
                guard AppKt.receivePaymentReturn(url: url.absoluteString) else { return }
                coordinator.browser?.dismiss(animated: true)
            }
    }
}
