import UIKit
import SwiftUI
import SafariServices
import ComposeApp
@preconcurrency import GoogleSignIn

struct ComposeView: UIViewControllerRepresentable {
    @MainActor
    final class Coordinator {
        weak var controller: UIViewController?
        weak var browser: SFSafariViewController?
        private var isSigningIn = false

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

        func requestGoogleIdToken(
            nonce: String,
            serverClientID: String,
            onResult: @escaping (_ idToken: String?, _ isCancelled: Bool) -> Void
        ) {
            // El SDK atiende un ingreso por vez: con otro encima, el primero se queda sin respuesta.
            guard !isSigningIn else { return onResult(nil, true) }
            let google = GIDSignIn.sharedInstance
            // El ID de cliente de iOS sale de GIDClientID, en Info.plist.
            guard let controller, let clientID = google.configuration?.clientID else { return onResult(nil, false) }
            google.configuration = GIDConfiguration(clientID: clientID, serverClientID: serverClientID)
            isSigningIn = true
            google.signIn(
                withPresenting: controller,
                hint: nil,
                additionalScopes: nil,
                nonce: nonce
            ) { [self] result, error in
                let idToken = result?.user.idToken?.tokenString
                // Quien niega el permiso en la página de Google también cancela.
                let isCancelled = (error as? GIDSignInError)?.code == .canceled
                // El SDK avisa en el hilo principal.
                MainActor.assumeIsolated {
                    isSigningIn = false
                    // La sesión es la del servidor: no queda en el teléfono la cuenta que guarda el SDK, con sus tokens.
                    google.signOut()
                    onResult(idToken, isCancelled)
                }
            }
        }
    }

    let coordinator: Coordinator

    func makeCoordinator() -> Coordinator { coordinator }

    func makeUIViewController(context: Context) -> UIViewController {
        let coordinator = context.coordinator
        let controller = MainViewControllerKt.MainViewController(
            openCheckout: { address in
                KotlinBoolean(value: coordinator.openCheckout(address))
            },
            requestGoogleIdToken: { nonce, serverClientID, onResult in
                coordinator.requestGoogleIdToken(nonce: nonce, serverClientID: serverClientID) { idToken, isCancelled in
                    _ = onResult(idToken, KotlinBoolean(value: isCancelled))
                }
            }
        )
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
                // El SDK también atiende rutas de otros esquemas: solo recibe las del suyo.
                if url.scheme?.hasPrefix("com.googleusercontent.apps.") == true {
                    GIDSignIn.sharedInstance.handle(url)
                    return
                }
                guard AppKt.receivePaymentReturn(url: url.absoluteString) else { return }
                coordinator.browser?.dismiss(animated: true)
            }
    }
}
