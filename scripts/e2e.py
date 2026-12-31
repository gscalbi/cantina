#!/usr/bin/env python3
"""Recorrido Android contra un servidor y una base descartables."""
import os
import json
import pathlib
import re
import socket
import subprocess
import sys
import tempfile
import time
import urllib.request
import urllib.error
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parent.parent
PACKAGE = "ar.com.cfbc.cantina"
SERIAL = os.environ.get("ANDROID_SERIAL")
if not SERIAL:
    sys.exit("Definí ANDROID_SERIAL con el emulador dedicado a la prueba.")
ADB = ["adb", "-s", SERIAL]
CARD = re.compile(r"\d+ de (oro|copa|espada|basto)")
# Lo primero que se pueda, en este orden; si no hay ninguno, una carta.
CLUB_CALLS = ("truco", "retruco", "vale_cuatro", "accept", "play_card")
MACHINE_CALLS = ("Siguiente mano", "Seguir la mano", "Seguir", "Quiero", "Truco")


def run(*args, **kwargs):
    return subprocess.run(args, check=True, **kwargs)


def adb(*args):
    try:
        return run(*ADB, *args, stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=40).stdout
    except subprocess.CalledProcessError as error:
        raise RuntimeError("Falló adb: " + error.stderr.decode(errors="replace").strip()) from error


def port():
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        return sock.getsockname()[1]


class Screen:
    nodes = ()  # Lo que había en pantalla cuando apareció lo último que se buscó.

    def dump(self):
        result = adb("shell", "uiautomator", "dump", "/sdcard/cantina-e2e.xml")
        if b"dumped to" not in result:
            return ET.Element("hierarchy")
        try:
            xml = adb("exec-out", "cat", "/sdcard/cantina-e2e.xml").decode()
            # Los importes llevan espacio duro.
            return ET.fromstring(xml.replace("\u00a0", " ").replace("&#160;", " "))
        except ET.ParseError:
            return ET.Element("hierarchy")

    def find(self, text, timeout=15, dismiss_chrome=False):
        deadline = time.monotonic() + timeout
        visible = []
        while time.monotonic() < deadline:
            root = self.dump()
            visible = [n.get("text") or n.get("content-desc") for n in root.iter("node")
                       if n.get("text") or n.get("content-desc")]
            for node in root.iter("node"):
                if any(value == text or value.startswith(text + " ·")
                       for value in (node.get("text", ""), node.get("content-desc", ""))):
                    self.nodes = list(root.iter("node"))
                    return node
            if dismiss_chrome:
                first_run_ids = {"com.android.chrome:id/terms_accept", "com.android.chrome:id/negative_button",
                                 "com.android.chrome:id/signin_fre_dismiss_button"}
                for node in root.iter("node"):
                    if node.get("resource-id") in first_run_ids:
                        self.touch(self.node_center(node), node.get("resource-id"))
                        break
            time.sleep(0.5)
        raise AssertionError(f"No apareció {text!r} en pantalla. Visibles: {visible}")

    def center(self, text, timeout=15):
        return self.node_center(self.find(text, timeout))

    def node_center(self, node):
        bounds = [int(x) for x in re.findall(r"\d+", node.attrib["bounds"])]
        return (bounds[0] + bounds[2]) // 2, (bounds[1] + bounds[3]) // 2

    def tap(self, text, timeout=15):
        self.touch(self.center(text, timeout), text)

    def touch(self, point, text):
        adb("shell", "input", "tap", *map(str, point))
        print("Toque:", text, flush=True)

    def wait_gone(self, text, timeout=15):
        deadline = time.monotonic() + timeout
        while time.monotonic() < deadline:
            # Un volcado fallido llega vacío y no prueba que el texto se haya ido.
            values = [n.get(key) for n in self.dump().iter("node") for key in ("text", "content-desc")]
            if values and text not in values:
                return
            time.sleep(0.5)
        raise AssertionError(f"Sigue {text!r} en pantalla")

    def swipe_up(self):
        size = adb("shell", "wm", "size").decode()
        width, height = map(int, re.findall(r"(\d+)x(\d+)", size)[-1])
        adb("shell", "input", "swipe", str(width // 2), str(height * 8 // 10),
            str(width // 2), str(height * 4 // 10), "400")

    def scroll_tracking(self):
        size = adb("shell", "wm", "size").decode()
        width, height = map(int, re.findall(r"(\d+)x(\d+)", size)[-1])
        adb("shell", "input", "swipe", str(width // 2), str(height * 6 // 10),
            str(width // 2), str(height * 3 // 10), "400")

    def swipe_down(self):
        size = adb("shell", "wm", "size").decode()
        width, height = map(int, re.findall(r"(\d+)x(\d+)", size)[-1])
        adb("shell", "input", "swipe", str(width // 2), str(height * 3 // 10),
            str(width // 2), str(height * 8 // 10), "200")
        time.sleep(1)

    def fill(self, fields, below, button):
        # Con un campo enfocado, uiautomator no vuelca la pantalla: se ubica todo antes de escribir. Lo que está más
        # abajo se escribe primero, y después se vuelve arriba de todo. El teclado corre la pantalla: se
        # vuelve antes de cada campo.
        points = [self.center(label) for label, _ in fields]
        submit = self.center(button)
        self.swipe_up()
        self.write(self.center(below[0]), *below)
        self.swipe_down()
        for point, field in zip(points, fields):
            self.swipe_down()
            self.write(point, *field)
        self.touch(submit, button)

    def write(self, point, label, value):
        self.touch(point, label)
        adb("shell", "input", "text", value.replace(" ", "%s"))
        self.hide_keyboard()

    def hide_keyboard(self):
        # Back sin teclado a la vista cerraría la pantalla.
        for _ in range(20):
            if b"mInputShown=true" in adb("shell", "dumpsys", "input_method"):
                adb("shell", "input", "keyevent", "4")
                time.sleep(1)  # El teclado tarda en irse y taparía el toque siguiente.
                break
            time.sleep(0.1)


def sign_in(screen, role):
    screen.tap("Continuar para confirmar")
    screen.find("Ingresar")
    screen.swipe_up()
    screen.tap("Ingresar como " + role + " de prueba")
    screen.find("Confirmar pedido")


def select_cash(screen):
    # Con el formulario a la vista, en una pantalla chica el pago queda más abajo.
    try:
        screen.find("Mercado Pago", 5)
    except AssertionError:
        screen.swipe_up()
        screen.find("Mercado Pago")
    screen.tap("Efectivo")
    screen.swipe_down()


def pay_in_simulator(screen):
    button = screen.find("Pagar", 60, dismiss_chrome=True)
    screen.touch(screen.node_center(button), "Pagar")
    screen.wait_gone("Pagar", 60)

def back_to_menu(screen):
    screen.tap("Volver a Mi pedido")
    screen.tap("Volver a La carta")
    screen.find("La cantina")


def sign_out(screen):
    screen.tap("Mi cuenta")
    screen.tap("Cerrar sesión")
    screen.find("La cantina")
    # Lo que armó la cuenta que se fue no queda para la que ingrese después.
    screen.wait_gone("Ver mi pedido (1)")


def edit_name(screen, first, last):
    screen.tap("Mi cuenta")
    screen.tap("Editar nombre")
    # Con un campo enfocado no se puede volcar la pantalla: se ubica todo antes de escribir.
    points = [screen.center(label) for label in ("Nombre", "Apellido", "Guardar nombre")]
    screen.write(points[0], "Nombre", first)
    screen.write(points[1], "Apellido", last)
    screen.touch(points[2], "Guardar nombre")
    screen.find(first + " " + last)
    screen.tap("Volver a La carta")


def check_step_times(screen, reached, pending=()):
    """Cada paso que ocurrió dice su hora; los que faltan, no."""
    screen.scroll_tracking()
    screen.find((*reached, *pending)[-1])
    texts = [node.get("text") or node.get("content-desc") for node in screen.nodes]
    for step in (*reached, *pending):
        following = texts[texts.index(step) + 1:][:1]
        has_time = bool(following and re.fullmatch(r"\d\d:\d\d", following[0] or ""))
        assert has_time == (step in reached), f"Hora de {step!r}: {following}"
    print("Pasos con hora:", ", ".join(reached), flush=True)


def delete_account(screen):
    screen.tap("Mi cuenta")
    screen.find("Juan Perez")
    screen.tap("Eliminar mi cuenta")
    screen.find("¿Seguro que querés eliminarla?")
    # El título dice lo mismo que el botón, que está al pie.
    buttons = [node for node in screen.nodes if node.get("text") == "Eliminar mi cuenta"]
    screen.touch(screen.node_center(buttons[-1]), "Eliminar mi cuenta (botón)")


def add_item(screen, quantity=1):
    screen.tap("Milanesa napolitana")
    screen.find("Guarnición")
    screen.tap("Ensalada mixta")
    for _ in range(quantity - 1):
        screen.tap("Sumar uno")
    screen.tap("Agregar")
    screen.find("Mi pedido")


def api(server_port, method, path, payload=None, token=None, headers=None):
    request = urllib.request.Request(f"http://localhost:{server_port}{path}", method=method,
                                     data=None if payload is None else json.dumps(payload).encode(),
                                     headers={"Content-Type": "application/json", **(headers or {})})
    if token:
        request.add_header("Authorization", "Bearer " + token)
    with urllib.request.urlopen(request, timeout=10) as response:
        body = response.read()
        return json.loads(body) if body else None


def dev_token(server_port, account):
    return api(server_port, "POST", "/auth/dev", {"account": account})["accessToken"]


def rejected_order(server_port, problem):
    order = {"pickup": True, "phone": "0000000000", "expectedDeliveryFeeCents": 0,
             "lines": [{"productId": "mila", "quantity": 1, "expectedUnitPriceCents": 990000,
                        "options": {"guarnicion": "ensalada", "tamano": "individual"}}]}
    token = dev_token(server_port, "customer")
    try:
        api(server_port, "POST", "/orders", order, token, {"Idempotency-Key": "e2e-" + problem})
    except urllib.error.HTTPError as error:
        assert error.code == 409 and json.load(error)["problem"] == problem
        print("Servidor rechazó:", problem, flush=True)
    else:
        raise AssertionError("El servidor aceptó el pedido con " + problem)


def advance_from_server(server_port, order_id, status="in_kitchen"):
    api(server_port, "POST", f"/staff/orders/{order_id}/status", {"status": status}, dev_token(server_port, "staff"))


def change_price_from_server(server_port, cents):
    products = [product for category in api(server_port, "GET", "/menu")["categories"]
                for product in category["products"]]
    version = next(product["version"] for product in products if product["id"] == "mila")
    api(server_port, "PATCH", "/staff/products/mila", {"version": version, "priceCents": cents},
        dev_token(server_port, "staff"))


def club_table(server_port):
    """Un partido de truco entre las dos cuentas, cada una con lo que le contesta el servidor."""
    tokens = [dev_token(server_port, account) for account in ("customer", "staff")]
    table_id = api(server_port, "POST", "/games/tables",
                   {"game": "truco", "target": 15, "seats": 2, "withFlor": False, "withJokers": False,
                    "withCode": True}, tokens[0])["id"]
    path = f"/games/tables/{table_id}"
    code = api(server_port, "GET", "/games/table", token=tokens[0])["code"]
    api(server_port, "POST", "/games/seat", {"code": code}, tokens[1])

    def views():
        return [api(server_port, "GET", "/games/table", token=token) for token in tokens]

    tables = views()
    moves = 0
    while tables[0]["status"] == "playing":
        assert moves < 300, "La partida entre cuentas no termina"
        turn = tables[0]["truco"]["turn"]
        if turn is None:
            for token in tokens:
                version = api(server_port, "GET", "/games/table", token=token)["version"]
                api(server_port, "POST", path + "/next-hand", {"version": version}, token)
        else:
            assert not set(tables[0]["truco"]["cards"]) & set(tables[1]["truco"]["cards"]), "Se ven cartas ajenas"
            legal = tables[turn]["truco"]["legalMoves"]
            assert legal and not tables[1 - turn]["truco"]["legalMoves"], "Puede jugar quien no tiene el turno"
            # Subir el truco siempre que se pueda termina el partido en pocas manos.
            move = min(legal, key=lambda each: (CLUB_CALLS + (each["type"],)).index(each["type"]))
            api(server_port, "POST", path + "/moves", {"version": tables[turn]["version"], **move}, tokens[turn])
            moves += 1
        tables = views()
    winner = tables[0]["winner"]
    assert winner == tables[1]["winner"] and tables[0]["truco"]["scores"][winner] >= 15, tables
    for token in tokens:
        api(server_port, "DELETE", path + "/seat", token=token)
    print(f"OK: truco entre dos cuentas, {tables[0]['truco']['scores']} en {moves} jugadas", flush=True)


def machine_match(screen, server_port, order_id):
    """Un partido contra la máquina. En el medio el pedido queda listo, se lo mira y se vuelve a la misma mano."""
    screen.tap("Juegos")
    screen.tap("Truco")
    screen.tap("Fácil")
    screen.tap("15")
    screen.tap("Empezar")
    order_seen = False
    deadline = time.monotonic() + 900
    while time.monotonic() < deadline:
        nodes = list(screen.dump().iter("node"))
        if any(node.get("text") == "Jugar otra" for node in nodes):
            break
        # El texto de un botón apagado figura prendido, y una carta en la mesa se llama igual que en la mano.
        active = [node for node in nodes if node.get("clickable") == node.get("enabled") == "true"]
        calls = [label for text in MACHINE_CALLS for node in active for label in node if label.get("text") == text]
        hand = [node for node in active if CARD.fullmatch(node.get("content-desc"))]
        if hand and not order_seen:
            advance_from_server(server_port, order_id, "ready_for_pickup")
            screen.tap("¡Ya podés pasar!")
            screen.find(f"Pedido {order_id}")
            screen.tap("Volver a la partida")
            screen.find("Truco a 15")
            assert cards_on(screen.nodes) == cards_on(nodes), "La partida no siguió igual"
            order_seen = True
        elif calls or hand:
            node = (calls or hand)[0]
            screen.touch(screen.node_center(node), node.get("text") or node.get("content-desc"))
    screen.find("Jugar otra")
    assert order_seen
    texts = [node.get("text") for node in screen.nodes]
    assert {"¡Ganaste!", "Ganó la máquina"} & set(texts), texts
    screen.tap("Volver a la sala")
    screen.find("Sala de juegos")
    screen.tap("Volver")
    print("OK: partido contra la máquina mientras avanza el pedido", flush=True)


def cards_on(nodes):
    return sorted(node.get("content-desc") for node in nodes if CARD.search(node.get("content-desc")))


def scenario(server_port):
    s = Screen()
    s.find("La cantina", 60)
    s.find("Milanesa napolitana", 60)
    s.find("Abierta")
    add_item(s, 2)
    s.find("Ensalada mixta · Individual")
    s.find("$ 20.800")
    sign_in(s, "cliente")
    back_to_menu(s)
    edit_name(s, "Juan", "Perez")
    s.tap("Ver mi pedido (2)")
    s.tap("Continuar para confirmar")
    s.find("Confirmar pedido")
    select_cash(s)
    # «Guardar para la próxima» viene prendido.
    s.fill([("Ej. San Martín 124", "Calle 123"), ("Indicaciones (opcional)", "Porton verde"),
            ("000 000-0000", "0000000000")], ("Monto en pesos", "30000"), "Confirmar")
    s.find("La cantina lo recibió")
    check_step_times(s, ["Recibido"], ["En cocina", "En camino", "Entregado"])
    s.tap("Volver a la carta")
    sign_out(s)
    add_item(s)
    sign_in(s, "cantina")
    back_to_menu(s)
    s.tap("Pedidos")
    s.find("Comanda 1 · Perez, Juan")
    s.find("Calle 123")
    s.find("Porton verde")
    s.find("$ 20.800")
    s.find("Paga con $ 30.000 · Vuelto $ 9.200")
    s.tap("Aceptar pedido")
    s.tap("Enviar a domicilio")
    s.tap("Cobré y entregué")
    s.find("No hay pedidos listos.")
    s.tap("Editar menú")
    s.find("Editar")
    # El primero es el del costo de envío.
    edit = [node for node in s.nodes if node.get("text") == "Editar"][1]
    s.touch(s.node_center(edit), "Editar")
    save = s.center("Guardar cambios")
    s.tap("9800")
    adb("shell", "input", "keyevent", "123", "67", "67", "67", "67")
    adb("shell", "input", "text", "9900")
    s.hide_keyboard()
    s.touch(save, "Guardar cambios")
    s.find("Desde $ 9.900")
    s.tap("Con stock")
    s.find("Sin stock")
    rejected_order(server_port, "out_of_stock")
    s.tap("Abierta")
    s.find("Cerrada")
    rejected_order(server_port, "shop_closed")
    s.tap("Ver carta")
    s.find("La cantina")
    s.find("Sin stock")
    s.find("Cerrada")
    s.tap("Milanesa napolitana")
    s.find("La cantina")
    s.tap("Pedidos")
    s.tap("Cerrada")
    s.find("Abierta")
    s.tap("Editar menú")
    s.tap("Sin stock")
    s.wait_gone("Sin stock")
    s.tap("Ver carta")
    sign_out(s)
    add_item(s)
    sign_in(s, "cliente")
    back_to_menu(s)
    s.find("$ 9.900")
    change_price_from_server(server_port, 995000)
    s.tap("Ver mi pedido (1)")
    s.tap("Continuar para confirmar")
    s.find("Confirmar pedido")
    select_cash(s)
    # Del primer pedido quedaron guardados la dirección y el teléfono: no se vuelve a escribir nada.
    s.find("Calle 123")
    s.find("0000000000")
    s.tap("Confirmar")
    s.find("Cambios en tu pedido")
    s.tap("Aceptar cambios y seguir")
    s.tap("Confirmar")
    s.find("La cantina lo recibió")
    s.tap("Volver a la carta")
    sign_out(s)
    add_item(s)
    sign_in(s, "cantina")
    back_to_menu(s)
    s.tap("Pedidos")
    s.find("Comanda 2 · Perez, Juan")
    s.find("Calle 123")
    s.find("Porton verde")
    s.tap("Rechazar")
    s.tap("Sin stock")
    s.tap("Rechazar pedido 2")
    s.tap("Ver carta")
    sign_out(s)
    add_item(s)
    sign_in(s, "cliente")
    back_to_menu(s)
    s.tap("Pedido 2")
    s.find("Pedido rechazado")
    s.find("Se agotó un producto de tu pedido.")
    s.tap("Volver a la carta")
    s.tap("Ver mi pedido (1)")
    s.tap("Retiro en sede")
    s.tap("Continuar para confirmar")
    select_cash(s)
    s.tap("Confirmar")
    s.find("La cantina lo recibió")
    started = time.monotonic()
    advance_from_server(server_port, 3)
    s.find("Ya está en cocina", timeout=10)
    assert time.monotonic() - started <= 10, "La actualización tardó más de 10 segundos"
    check_step_times(s, ["Recibido", "En cocina"], ["Listo para retirar", "Retirado"])
    print("OK: delivery entregado, segundo pedido sin escribir y rechazado, carta actualizada y seguimiento en menos de 10 s", flush=True)


def paid_order(screen):
    add_item(screen)
    screen.tap("Delivery")
    screen.tap("Continuar para confirmar")
    screen.find("Confirmar pedido")
    screen.tap("Mercado Pago")
    screen.tap("Confirmar")
    pay_in_simulator(screen)
    screen.find("La cantina lo recibió", 60)
    screen.scroll_tracking()
    screen.scroll_tracking()
    screen.find("Pagado · Mercado Pago", 60)


def paid_scenarios(server_port):
    s = Screen()
    s.tap("Volver a la carta")
    # La franja del inicio sigue al pedido sin salir de la carta y se va al terminar.
    s.find("Ya está en cocina")
    delete_account(s)
    s.find("Tenés un pedido en curso o una devolución pendiente. Esperá a que termine para eliminar tu cuenta.")
    s.tap("Volver a Mi cuenta")
    s.tap("Volver a La carta")
    club_table(server_port)
    machine_match(s, server_port, 3)
    s.find("¡Ya podés pasar!")
    s.tap("Pedido 3")
    check_step_times(s, ["Recibido", "En cocina", "Listo para retirar"], ["Retirado"])
    s.tap("Volver a la carta")
    advance_from_server(server_port, 3, "delivered")
    s.wait_gone("¡Ya podés pasar!")
    paid_order(s)
    s.tap("Volver a la carta")
    sign_out(s)
    add_item(s)
    sign_in(s, "cantina")
    back_to_menu(s)
    s.tap("Pedidos")
    s.find("Pagado · Mercado Pago")
    s.tap("Aceptar pedido")
    s.tap("Enviar a domicilio")
    s.tap("Ver carta")
    sign_out(s)
    add_item(s)
    sign_in(s, "cliente")
    back_to_menu(s)
    s.tap("Pedido 4")
    advance_from_server(server_port, 4, "delivered")
    s.find("¡Que lo disfrutes!")
    check_step_times(s, ["Recibido", "En cocina", "En camino", "Entregado"])
    s.tap("Volver a la carta")
    s.tap("Ver mi pedido (1)")
    s.tap("Retiro en sede")
    s.tap("Continuar para confirmar")
    s.tap("Mercado Pago")
    s.tap("Confirmar")
    pay_in_simulator(s)
    s.find("La cantina lo recibió", 60)
    s.scroll_tracking()
    s.scroll_tracking()
    s.find("Pagado · Mercado Pago", 60)
    s.tap("Volver a la carta")
    sign_out(s)
    add_item(s)
    sign_in(s, "cantina")
    back_to_menu(s)
    s.tap("Pedidos")
    s.find("Pagado · Mercado Pago")
    s.tap("Rechazar")
    s.tap("Sin stock")
    s.tap("Rechazar pedido 5")
    s.tap("Ver carta")
    sign_out(s)
    add_item(s)
    sign_in(s, "cliente")
    back_to_menu(s)
    s.tap("Pedido 5")
    s.find("Pedido rechazado")
    s.scroll_tracking()
    s.scroll_tracking()
    s.find("Devolución confirmada", 60)
    print("OK: pago entregado y pago rechazado con devolución confirmada", flush=True)


def deletion_scenario():
    s = Screen()
    s.tap("Volver a la carta")
    delete_account(s)
    s.find("La cantina")
    s.wait_gone("Ver mi pedido (1)")
    # La misma persona vuelve a ingresar y empieza sin nombre, dirección, teléfono ni pedido.
    add_item(s)
    sign_in(s, "cliente")
    s.find("Ej. San Martín 124")
    s.find("000 000-0000")
    back_to_menu(s)
    s.tap("Mi cuenta")
    s.find("Sin direcciones")
    s.find("Sin teléfonos")
    s.wait_gone("Juan Perez")
    print("OK: cuenta eliminada con sus datos", flush=True)


def main():
    sdk = os.environ.get("ANDROID_HOME")
    if sdk:
        os.environ["PATH"] = str(pathlib.Path(sdk) / "platform-tools") + os.pathsep + os.environ["PATH"]
    adb("get-state")
    server_port = port()
    gradle = str(ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew"))
    run(gradle, ":server:installDist", ":androidApp:assembleDebug",
        f"-Pcantina.apiBaseUrl=http://localhost:{server_port}", cwd=ROOT)
    java = str(pathlib.Path(os.environ["JAVA_HOME"]) / "bin" / ("java.exe" if os.name == "nt" else "java"))
    classpath = str(ROOT / "server" / "build" / "install" / "server" / "lib" / "*")
    env = {key: value for key, value in os.environ.items() if not key.startswith("CANTINA_")}
    env.update(CANTINA_PORT=str(server_port), CANTINA_DEV_LOGIN="true", CANTINA_PRODUCTION="false",
               CANTINA_SAMPLE_MENU="true", CANTINA_EMBEDDED_POSTGRES_PORT=str(port()),
               CANTINA_MERCADOPAGO_SIMULATED_URL=f"http://localhost:{server_port}")
    with tempfile.TemporaryDirectory(prefix="cantina-e2e-") as directory:
        log_path = pathlib.Path(directory) / "server.log"
        # Cerrar stdin termina la JVM normalmente y ejecuta el shutdown hook de Postgres también en Windows.
        source = pathlib.Path(directory) / "E2eServer.java"
        source.write_text("""public class E2eServer {
    public static void main(String[] args) throws Exception {
        new Thread(() -> ar.com.cfbc.cantina.server.ApplicationKt.main()).start();
        System.in.read();
        System.exit(0);
    }
}
""", encoding="utf-8")
        javac = str(pathlib.Path(os.environ["JAVA_HOME"]) / "bin" / ("javac.exe" if os.name == "nt" else "javac"))
        run(javac, "-cp", classpath, str(source))
        with log_path.open("w") as log:
            server = subprocess.Popen([java, "-cp", classpath + os.pathsep + directory, "E2eServer"],
                                      cwd=directory, env=env, stdin=subprocess.PIPE, stdout=log,
                                      stderr=subprocess.STDOUT)
            installed = False
            reversed_port = False
            animator_scale = None
            try:
                deadline = time.monotonic() + 90
                while True:
                    try:
                        urllib.request.urlopen(f"http://localhost:{server_port}/health", timeout=1).read()
                        break
                    except OSError:
                        if server.poll() is not None or time.monotonic() > deadline:
                            raise RuntimeError("El servidor no arrancó: " + log_path.read_text(errors="replace")[-1500:])
                        time.sleep(1)
                adb("reverse", f"tcp:{server_port}", f"tcp:{server_port}")
                reversed_port = True
                adb("install", "-r", str(ROOT / "androidApp/build/outputs/apk/debug/androidApp-debug.apk"))
                installed = True
                adb("shell", "pm", "clear", PACKAGE)
                adb("shell", "rm", "-f", "/sdcard/cantina-e2e.xml")
                subprocess.run(ADB + ["shell", "pm", "grant", PACKAGE, "android.permission.ACCESS_LOCAL_NETWORK"],
                               stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
                # Con una escena en movimiento, uiautomator nunca encuentra la pantalla quieta y no la vuelca.
                animator_scale = adb("shell", "settings", "get", "global", "animator_duration_scale").decode().strip()
                adb("shell", "settings", "put", "global", "animator_duration_scale", "0")
                adb("shell", "monkey", "-p", PACKAGE, "1")
                scenario(server_port)
                paid_scenarios(server_port)
                deletion_scenario()
            finally:
                if animator_scale is not None:
                    restore = ["delete", "global", "animator_duration_scale"] if animator_scale == "null" else \
                        ["put", "global", "animator_duration_scale", animator_scale]
                    subprocess.run(ADB + ["shell", "settings", *restore], stdout=subprocess.DEVNULL,
                                   stderr=subprocess.DEVNULL)
                if installed:
                    subprocess.run(ADB + ["shell", "rm", "-f", "/sdcard/cantina-e2e.xml"],
                                   stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
                    subprocess.run(ADB + ["uninstall", PACKAGE], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
                if reversed_port:
                    subprocess.run(ADB + ["reverse", "--remove", f"tcp:{server_port}"], stdout=subprocess.DEVNULL,
                                   stderr=subprocess.DEVNULL)
                if server.poll() is None:
                    server.stdin.close()
                    server.wait(timeout=30)


if __name__ == "__main__":
    main()
