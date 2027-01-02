/// Una captura: qué se toca para llegar desde la anterior, si después se desplaza y qué texto prueba que la pantalla
/// llegó con sus datos.
struct Screen {
    let name: String
    let taps: [String]
    let scrolls: Bool
    let shows: String

    init(_ name: String, tap taps: [String] = [], scrolls: Bool = false, shows: String) {
        self.name = name
        self.taps = taps
        self.scrolls = scrolls
        self.shows = shows
    }
}

/// El recorrido, en orden. Para sumar una pantalla alcanza con una línea, con los textos que lee VoiceOver, enteros o
/// por donde empiezan. Los datos del cliente los carga `scripts/ios_screenshots.sh`.
let screens = [
    Screen("carta", shows: "Abierta"),
    Screen("carta-desplazada", scrolls: true, shows: "Carta"),
    Screen("detalle", tap: ["Milanesa napolitana"], shows: "Guarnición"),
    Screen("pedido", tap: ["Ensalada mixta", "Agregar"], shows: "Continuar para confirmar"),
    Screen("ingresar", tap: ["Continuar para confirmar"], shows: "Ya falta poco"),
    Screen("confirmar", tap: ["Ingresar como cliente de prueba"], shows: "San Martín 124"),
    Screen("seguimiento", tap: ["Efectivo", "Confirmar"], shows: "La cantina lo recibió"),
    Screen("carta-con-pedido", tap: ["Volver a la carta"], shows: "Pedido 1"),
    Screen("cuenta", tap: ["Cuenta"], shows: "Ana Pérez"),
    Screen("juegos", tap: ["Juegos"], shows: "Sala de juegos"),
    Screen("carta-al-salir", tap: ["Cuenta", "Cerrar sesión"], shows: "Abierta"),
    Screen("cuenta-sin-sesion", tap: ["Cuenta"], shows: "Ingresá con tu cuenta"),
    Screen("cantina-pedidos", tap: ["Ingresar como cantina de prueba", "Cantina"], shows: "Comanda 1"),
    Screen("editar-menu", tap: ["Editar menú"], shows: "Costo de envío"),
    Screen("carta-de-la-cantina", tap: ["Ver pedidos", "Carta"], shows: "Abierta"),
]
