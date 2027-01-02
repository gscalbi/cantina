import XCTest

/// Recorre `screens` y guarda una captura de cada una en `SCREENSHOTS_DIR`, una carpeta de la Mac.
@MainActor
final class ScreenshotTests: XCTestCase {
    private let app = XCUIApplication()

    func testScreens() throws {
        continueAfterFailure = false
        let environment = ProcessInfo.processInfo.environment
        let folder = URL(fileURLWithPath: try XCTUnwrap(environment["SCREENSHOTS_DIR"]))
        app.launch()
        XCUIDevice.shared.orientation = environment["SCREENSHOTS_LANDSCAPE"] == "true" ? .landscapeLeft : .portrait
        do {
            for screen in screens {
                for text in screen.taps { try tap(text) }
                try waitUntilShown(screen.shows)
                try stillScreenshot().write(to: folder.appendingPathComponent(screen.name + ".png"))
            }
        } catch {
            // Lo que había en pantalla dice por qué no siguió.
            try XCUIScreen.main.screenshot().pngRepresentation.write(to: folder.appendingPathComponent("error.png"))
            try Data(app.debugDescription.utf8).write(to: folder.appendingPathComponent("error.txt"))
            throw error
        }
    }

    private func tap(_ text: String) throws {
        let deadline = Date().addingTimeInterval(60)
        var tries = 0
        while Date() < deadline {
            if let element = matches(text).first(where: \.isHittable) {
                // En medio de una transición todavía se está moviendo.
                let frame = element.frame
                wait(seconds: 0.3)
                if element.exists, element.frame == frame {
                    press(element)
                    return
                }
            } else {
                // Primero se espera a que cargue; después se busca hacia abajo y, si no estaba, hacia arriba.
                wait(seconds: 0.5)
                if tries >= 4 { scroll(down: (tries / 8) % 2 == 0) }
                tries += 1
            }
        }
        throw MissingText(text: text)
    }

    /// Con la Mac exigida, a veces la app no recibe el toque: si no cambia nada en pantalla, se repite.
    private func press(_ element: XCUIElement) {
        let center = element.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5))
        for _ in 0..<3 {
            let before = XCUIScreen.main.screenshot().pngRepresentation
            center.tap()
            for _ in 0..<5 {
                if XCUIScreen.main.screenshot().pngRepresentation != before { return }
                wait(seconds: 1)
            }
            guard element.exists else { return }
        }
    }

    private func waitUntilShown(_ text: String) throws {
        let deadline = Date().addingTimeInterval(60)
        while matches(text).isEmpty {
            guard Date() < deadline else { throw MissingText(text: text) }
            wait(seconds: 0.5)
        }
    }

    /// Los que dicen exactamente `text` o, si no hay ninguno, los que empiezan así: una fila se lee entera.
    private func matches(_ text: String) -> [XCUIElement] {
        for format in ["label == %@", "label BEGINSWITH %@"] {
            let found = app.descendants(matching: .any).matching(NSPredicate(format: format, text))
                .allElementsBoundByIndex
            if !found.isEmpty { return found }
        }
        return []
    }

    /// Acostado, lo de arriba y los botones de abajo dejan poco lugar a la lista: hay que apoyar el dedo ahí.
    private func scroll(down: Bool) {
        let low = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.68))
        let high = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.25))
        if down {
            low.press(forDuration: 0.05, thenDragTo: high)
        } else {
            high.press(forDuration: 0.05, thenDragTo: low)
        }
    }

    /// Espera a que se asienten fotos y transiciones. Una escena animada no se queda quieta: se captura igual.
    private func stillScreenshot() -> Data {
        var last = Data()
        for _ in 0..<8 {
            wait(seconds: 1)
            let current = XCUIScreen.main.screenshot().pngRepresentation
            if current == last { break }
            last = current
        }
        return last
    }

    private func wait(seconds: TimeInterval) {
        RunLoop.current.run(until: Date().addingTimeInterval(seconds))
    }
}

private struct MissingText: LocalizedError {
    let text: String
    var errorDescription: String? { "No apareció «\(text)» en pantalla" }
}
