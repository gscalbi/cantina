# Investigación inicial

Relevado el 24/12/2026. Lo que no se pudo confirmar está dicho.

## El club

- **Conesa Foot Ball Club (CFBC)**, fundado el 15/01/1922, en Conesa, partido de San Nicolás, provincia de Buenos Aires.
  Juega en la Liga Nicoleña. Fuentes: [cfbc.com.ar](https://www.cfbc.com.ar), [Instagram](https://www.instagram.com/conesafootballclub/).
- Conesa tiene 2.337 habitantes según el censo 2022 ([Wikipedia](https://es.wikipedia.org/wiki/Conesa_(Buenos_Aires))).
- Colores celeste y blanco. La web usa `#00BDEB`, `#00718D` y `#0A0C0E`, con Barlow y Barlow Condensed.
- El **buffet está en la sede social**, con aire acondicionado y salón para eventos. La web pide consultar horarios y opciones en la sede.
- El club ya tiene [app de socios](https://socios.cfbc.com.ar) (número de socio y DNI) y [tienda online](https://tienda.cfbc.com.ar).

**No está publicado:** menú, precios, horarios, zona y costo de envío, ni responsable de la cantina. Hay que pedirlos.

## Pagos

**Mercado Pago: sí, en la primera versión.** Con Checkout Pro el servidor crea la preferencia, la app abre el pago en una pestaña del
navegador (Custom Tabs o Safari View Controller) y vuelve por enlace.
[Documentación](https://www.mercadopago.com.ar/developers/es/docs/checkout-pro/mobile-integration/swift).
Hace falta un servidor con HTTPS para el Access Token y los avisos de pago.

**Cuenta DNI: queda afuera por ahora.** Banco Provincia no publica una API. Lo que documenta es:

- Link de pago creado a mano en Cuenta DNI Comercios: un solo uso, vence a las 72 horas.
- QR y terminales, para cobrar en persona.
- Para sistemas propios, un convenio que se pide al oficial de cuenta o al 0810 666 2364.

Fuentes: [preguntas frecuentes](https://www.bancoprovincia.com.ar/cuentadni/contenidos/cdniComerciosFaq/) y
[terminales](https://www.bancoprovincia.com.ar/cuentadni/contenidos/cdniComerciosFiserv/).

## Decisiones

| Tema | Decisión |
|---|---|
| Plataformas | Android e iOS, con Kotlin Multiplatform y Compose Multiplatform |
| Primera versión | Clientes y cantina. Repartidor, más adelante |
| Entrega | Delivery y retiro en la sede |
| Pagos | Mercado Pago y efectivo |
| Ingreso | El menú se ve como invitado; para pedir, Google o Apple |
| Cantina | Misma app, con otro rol |
| Identidad | El club autorizó el uso del nombre y el escudo |
| Menú | De ejemplo hasta tener el real |
