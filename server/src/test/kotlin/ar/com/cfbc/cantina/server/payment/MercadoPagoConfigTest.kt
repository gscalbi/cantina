package ar.com.cfbc.cantina.server.payment

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import kotlin.test.Test

class MercadoPagoConfigTest {
    private val keys =
        mapOf("CANTINA_MERCADOPAGO_ACCESS_TOKEN" to "token", "CANTINA_MERCADOPAGO_WEBHOOK_SECRET" to "secret")
    private val simulated = mapOf("CANTINA_MERCADOPAGO_SIMULATED_URL" to "http://10.0.2.2:8080")

    private fun config(
        env: Map<String, String>,
        production: Boolean = false,
    ) = MercadoPagoConfig.fromEnvironment(env, production, port = 8080)

    @Test
    fun withoutKeysThereIsNoMercadoPago() {
        assertThat(config(emptyMap())).isNull()
        assertThat(config(emptyMap(), production = true)).isNull()
        assertThat(config(keys, production = true)?.apiUrl).isEqualTo("https://api.mercadopago.com")
    }

    @Test
    fun halfConfiguredOrSimulatedInProductionStopsTheStart() {
        for (key in keys) assertFailure { config(mapOf(key.toPair())) }.isInstanceOf<IllegalArgumentException>()
        assertFailure { config(simulated, production = true) }.isInstanceOf<IllegalArgumentException>()
        assertFailure { config(simulated + keys) }.isInstanceOf<IllegalArgumentException>()
    }

    @Test
    fun theTestBuyerIsOnlyATestUser() {
        val name = "CANTINA_MERCADOPAGO_TEST_PAYER_EMAIL"

        assertThat(config(keys + (name to "test@testuser.com"))?.testPayerEmail).isEqualTo("test@testuser.com")
        assertFailure { config(keys + (name to "alguien@example.com")) }.isInstanceOf<IllegalArgumentException>()
    }

    /** Valor calculado aparte con la fórmula que documenta Mercado Pago. */
    @Test
    fun theSignatureFollowsTheDocumentedManifest() {
        val signature =
            signNotification("webhook-secret", "ORD01JQ4S4KY8HWQ6NA5PXB65B3D3", "request-1", "1742505638683")

        assertThat(signature).isEqualTo("33075ccba3842bbc51f8d9f1b27c8b2cd3142931930ef0834e1bb2c86af7bd14")
    }
}
