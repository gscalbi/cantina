package ar.com.cfbc.cantina.feature.kitchen.presentation

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.time.Instant

class TicketUiTest {
    @Test
    fun headingPutsTheLastNameFirstAndTheDateUsesTheGivenZone() {
        val ticket =
            kitchenOrder(id = 7)
                .copy(
                    customerFirstName = "Ana",
                    customerLastName = "Pérez",
                    createdAt = Instant.parse("2027-01-05T02:04:00Z"),
                ).toTicketUi(TimeZone.of("UTC-3"))!!

        assertThat(ticket.heading).isEqualTo("7 · Pérez, Ana")
        assertThat(ticket.placedAt).isEqualTo("04/01 - 23:04")
    }

    @Test
    fun missingNameAndDateLeaveOnlyTheNumber() {
        val ticket = kitchenOrder(id = 7).copy(customerFirstName = " ").toTicketUi()!!

        assertThat(ticket.heading).isEqualTo("7")
        assertThat(ticket.placedAt).isNull()
    }

    @Test
    fun pickupShowsNoAddressNorInstructions() {
        val ticket =
            kitchenOrder(id = 7, isPickup = true)
                .copy(address = "San Martín 124", deliveryInstructions = "Timbre 2")
                .toTicketUi()!!

        assertThat(ticket.address).isNull()
        assertThat(ticket.instructions).isNull()
    }
}
