import UIKit
import XCTest

/// Recorren la app y guardan capturas en `SCREENSHOTS_DIR`, una carpeta de la Mac.
@MainActor
final class ScreenshotTests: XCTestCase {
    private let app = XCUIApplication()

    /// Recorre `screens`, con una captura de cada una.
    func testScreens() throws {
        try launch {
            for screen in screens {
                for text in screen.taps { try tap(text) }
                if screen.scrolls { scroll(down: true) }
                try waitUntilShown(screen.shows)
                try saveScreenshot(screen.name)
            }
        }
    }

    /// La barra sigue a la app, la app sigue a la barra, y en lo que se abre desde una raíz no hay barra. Va con
    /// Reducir transparencia, que es cuando el sistema la dibuja opaca.
    func testTabBar() throws {
        try launch {
            XCTAssertTrue(UIAccessibility.isReduceTransparencyEnabled)
            try waitUntilSelected("Carta")
            try saveScreenshot("barra-carta")
            try tap("Ensalada mixta")
            try waitUntil("la barra se oculta") { !self.app.tabBars.firstMatch.isHittable }
            try saveScreenshot("barra-oculta")
            try tap("Agregar")
            try waitUntilSelected("Pedido, 1")
            try saveScreenshot("barra-pedido")
            for (tab, shown) in [
                ("Juegos", "Sala de juegos"), ("Cuenta", "Ingresá con tu cuenta"), ("Carta", "Abierta"),
                ("Pedido, 1", "Continuar para confirmar"), ("Carta", "Abierta"),
            ] {
                tabButton(tab).tap()
                try waitUntilShown(shown)
                try waitUntilSelected(tab)
                try saveScreenshot("barra-vuelta-" + tab.prefix(6).lowercased())
            }
        }
    }

    private func launch(_ walk: () throws -> Void) throws {
        continueAfterFailure = false
        app.launch()
        let isLandscape = ProcessInfo.processInfo.environment["SCREENSHOTS_LANDSCAPE"] == "true"
        XCUIDevice.shared.orientation = isLandscape ? .landscapeLeft : .portrait
        do {
            try walk()
        } catch {
            // Lo que había en pantalla dice por qué no siguió.
            try save(XCUIScreen.main.screenshot().pngRepresentation, as: "error.png")
            try save(Data(app.debugDescription.utf8), as: "error.txt")
            throw error
        }
    }

    private func saveScreenshot(_ name: String) throws {
        try save(stillScreenshot(), as: name + ".png")
    }

    private func save(_ data: Data, as name: String) throws {
        let folder = try XCTUnwrap(ProcessInfo.processInfo.environment["SCREENSHOTS_DIR"])
        try data.write(to: URL(fileURLWithPath: folder).appendingPathComponent(name))
    }

    private func tabButton(_ text: String) -> XCUIElement {
        app.tabBars.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", text)).firstMatch
    }

    private func waitUntilSelected(_ tab: String) throws {
        try waitUntil("\(tab), elegido en la barra") { self.tabButton(tab).exists && self.tabButton(tab).isSelected }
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
        try waitUntil(text) { !self.matches(text).isEmpty }
    }

    private func waitUntil(_ text: String, _ isTrue: () -> Bool) throws {
        let deadline = Date().addingTimeInterval(60)
        while !isTrue() {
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
