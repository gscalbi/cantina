/// Una captura: qué se toca para llegar desde la anterior y qué texto prueba que la pantalla llegó con sus datos.
struct Screen {
    let name: String
    let taps: [String]
    let shows: String

    init(_ name: String, tap taps: [String] = [], shows: String) {
        self.name = name
        self.taps = taps
        self.shows = shows
    }
}

/// El recorrido, en orden. Para sumar una pantalla alcanza con una línea, con los textos que lee VoiceOver, enteros o
/// por donde empiezan. Los datos del cliente los carga `scripts/ios_screenshots.sh`.
let screens = [
    Screen("carta", shows: "Abierta"),
    Screen("detalle", tap: ["Milanesa napolitana"], shows: "Guarnición"),
    Screen("pedido", tap: ["Ensalada mixta", "Agregar"], shows: "Continuar para confirmar"),
    Screen("ingresar", tap: ["Continuar para confirmar"], shows: "Ya falta poco"),
    Screen("confirmar", tap: ["Ingresar como cliente de prueba"], shows: "San Martín 124"),
    Screen("seguimiento", tap: ["Efectivo", "Confirmar"], shows: "La cantina lo recibió"),
    Screen("carta-con-pedido", tap: ["Volver a la carta"], shows: "Pedido 1"),
    Screen("cuenta", tap: ["Mi cuenta"], shows: "Ana Pérez"),
    Screen("juegos", tap: ["Volver a La carta", "Juegos"], shows: "Sala de juegos"),
    Screen("juegos-con-gente", tap: ["Con gente"], shows: "No hay mesas esperando"),
    Screen("carta-de-la-cantina", tap: ["Volver", "Mi cuenta", "Cerrar sesión", "Juegos", "Con gente", "Ingresar",
                                        "Ingresar como cantina de prueba", "Volver"], shows: "Pedidos"),
    Screen("cantina-pedidos", tap: ["Pedidos"], shows: "Comanda 1"),
    Screen("editar-menu", tap: ["Editar menú"], shows: "Costo de envío"),
]
