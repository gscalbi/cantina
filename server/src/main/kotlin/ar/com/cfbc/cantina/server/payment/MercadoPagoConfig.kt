package ar.com.cfbc.cantina.server.payment

import ar.com.cfbc.cantina.server.setting
import java.util.UUID

/**
 * No es una data class para que la clave no aparezca en un `toString` (PAY-3).
 *
 * @property returnUrl adónde vuelve la persona al salir del pago. Volver no prueba nada (PAY-4).
 * @property testPayerEmail comprador que se informa en lugar del de la sesión. Con credenciales de prueba, Mercado Pago
 *   solo acepta correos de `@testuser.com`.
 * @property simulatedCheckoutUrl si está, Mercado Pago es el simulador de este mismo servidor, y es la dirección con la
 *   que el teléfono ve al servidor.
 */
internal class MercadoPagoConfig(
    val apiUrl: String,
    val accessToken: String,
    val webhookSecret: String,
    val returnUrl: String? = null,
    val testPayerEmail: String? = null,
    val simulatedCheckoutUrl: String? = null,
) {
    companion object {
        private const val API_URL = "https://api.mercadopago.com"
        private const val TOKEN = "CANTINA_MERCADOPAGO_ACCESS_TOKEN"
        private const val SECRET = "CANTINA_MERCADOPAGO_WEBHOOK_SECRET"
        private const val RETURN_URL = "CANTINA_MERCADOPAGO_RETURN_URL"
        private const val TEST_PAYER = "CANTINA_MERCADOPAGO_TEST_PAYER_EMAIL"
        private const val TEST_PAYER_DOMAIN = "@testuser.com"
        private const val SIMULATED_URL = "CANTINA_MERCADOPAGO_SIMULATED_URL"

        /** `null` si no hay claves: Mercado Pago no se ofrece. */
        fun fromEnvironment(
            env: Map<String, String>,
            production: Boolean,
            port: Int,
        ): MercadoPagoConfig? {
            val token = env.setting(TOKEN)?.trim()
            val secret = env.setting(SECRET)?.trim()
            val returnUrl = env.setting(RETURN_URL)?.trim()
            val simulatedUrl = env.setting(SIMULATED_URL)?.trim()?.trimEnd('/')
            val testPayer = env.setting(TEST_PAYER)?.trim()
            require(testPayer == null || testPayer.endsWith(TEST_PAYER_DOMAIN)) {
                "$TEST_PAYER must end with $TEST_PAYER_DOMAIN"
            }
            require((token == null) == (secret == null)) { "Set both $TOKEN and $SECRET, or neither" }
            require(simulatedUrl == null || !production) { "$SIMULATED_URL cannot be used with CANTINA_PRODUCTION" }
            require(simulatedUrl == null || token == null) { "Set only one of $SIMULATED_URL and $TOKEN" }
            return when {
                simulatedUrl != null -> {
                    MercadoPagoConfig(
                        apiUrl = "http://127.0.0.1:$port${MercadoPagoPath.SIMULATOR}",
                        accessToken = "simulated",
                        webhookSecret = UUID.randomUUID().toString(),
                        returnUrl = returnUrl ?: simulatedUrl + MercadoPagoPath.RETURN,
                        simulatedCheckoutUrl = simulatedUrl,
                    )
                }

                token != null && secret != null -> {
                    MercadoPagoConfig(API_URL, token, secret, returnUrl, testPayer)
                }

                else -> {
                    null
                }
            }
        }
    }
}
