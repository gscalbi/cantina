package ar.com.cfbc.cantina.composeapp

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PaymentReturnTest {
    @Test
    fun acceptsOnlyPaymentReturnLinksAndIgnoresParameters() {
        assertTrue(receivePaymentReturn("cantina-cfbc://payment/return/42"))
        assertTrue(receivePaymentReturn("cantina-cfbc://payment/return/42?status=approved&payment_id=123"))
        assertFalse(receivePaymentReturn("cantina-cfbc://payment/return/42/other?status=approved"))
        assertFalse(receivePaymentReturn("https://payment/return/42?status=approved"))
        assertFalse(receivePaymentReturn("cantina-cfbc://payment/return/0"))
        assertFalse(receivePaymentReturn("cantina-cfbc://payment/return/9223372036854775808"))
    }
}
