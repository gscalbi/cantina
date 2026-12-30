import SwiftUI
import ComposeApp
import GoogleSignIn

@main
struct iOSApp: App {
    init() {
        // Si la app se cerró justo al terminar un ingreso, el SDK pudo dejar guardada la cuenta con sus tokens.
        GIDSignIn.sharedInstance.signOut()
        InitKoinKt.doInitKoin(config: nil)
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
