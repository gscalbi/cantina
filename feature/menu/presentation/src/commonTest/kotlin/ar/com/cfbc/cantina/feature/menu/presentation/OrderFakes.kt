package ar.com.cfbc.cantina.feature.menu.presentation

import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.SignInProvider
import ar.com.cfbc.cantina.feature.menu.domain.OptionGroup
import ar.com.cfbc.cantina.feature.menu.domain.OrderLine
import ar.com.cfbc.cantina.feature.menu.domain.OrderRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.OrderStatus
import ar.com.cfbc.cantina.feature.menu.domain.OrderSubmission
import ar.com.cfbc.cantina.feature.menu.domain.PlacedLine
import ar.com.cfbc.cantina.feature.menu.domain.PlacedOrder
import ar.com.cfbc.cantina.feature.menu.domain.Product
import ar.com.cfbc.cantina.feature.menu.domain.ProductOption
import ar.com.cfbc.cantina.feature.menu.domain.SubmitOrderError
import ar.com.cfbc.cantina.feature.menu.presentation.order.ActiveOrderStore
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderDraftStore
import ar.com.cfbc.cantina.feature.menu.presentation.order.PendingOrderStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

internal class InMemoryOrderDraftStore : OrderDraftStore {
    private var value: String? = null

    override fun read() = value

    override fun write(value: String?): Boolean {
        this.value = value
        return true
    }
}

internal class InMemoryActiveOrderStore : ActiveOrderStore {
    val orders = mutableMapOf<String, Long>()

    override fun read(owner: String) = orders[owner]

    override fun write(
        owner: String,
        orderId: Long?,
    ): Boolean {
        if (orderId == null) orders.remove(owner) else orders[owner] = orderId
        return true
    }
}

internal class InMemoryPendingOrderStore : PendingOrderStore {
    val values = mutableMapOf<String, String>()

    override fun read(owner: String) = values[owner]

    override fun write(
        owner: String,
        value: String?,
    ): Boolean {
        if (value == null) values.remove(owner) else values[owner] = value
        return true
    }
}

internal fun sessionOf(email: String) =
    AuthSession("session-$email", "access", "refresh", email, Role.CUSTOMER, SignInProvider.DEVELOPMENT)

internal class FakeSessionStorage(
    email: String? = Accounts.CUSTOMER_EMAIL,
) : SessionStorage {
    private val _session = MutableStateFlow(email?.let(::sessionOf))
    override val session: StateFlow<AuthSession?> = _session

    override suspend fun set(session: AuthSession?) {
        _session.value = session
    }

    override suspend fun replace(
        expected: AuthSession,
        new: AuthSession?,
    ): Boolean {
        _session.value = new
        return true
    }

    fun signInAs(email: String?) {
        _session.value = email?.let(::sessionOf)
    }
}

/** El servidor falso: contesta lo que se le encoló y recuerda cada envío. */
internal class FakeOrderRemoteDataSource : OrderRemoteDataSource {
    val submissions = mutableListOf<OrderSubmission>()
    val createResults = ArrayDeque<Result<PlacedOrder, SubmitOrderError>>()
    val getResults = ArrayDeque<Result<PlacedOrder, DataError.Network>>()
    var getCalls = 0
        private set

    override suspend fun create(submission: OrderSubmission): Result<PlacedOrder, SubmitOrderError> {
        submissions += submission
        return createResults.removeFirst()
    }

    override suspend fun get(orderId: Long): Result<PlacedOrder, DataError.Network> {
        getCalls++
        return if (getResults.size > 1) getResults.removeFirst() else getResults.first()
    }
}

internal val Milanesa =
    Product(
        id = "mila",
        name = "Milanesa",
        description = "Con guarnición",
        price = Money(1_000_000),
        inStock = true,
        optionGroups =
            listOf(
                OptionGroup(
                    id = "guarnicion",
                    name = "Guarnición",
                    options = listOf(ProductOption("pure", "Puré", Money(50_000))),
                ),
            ),
    )

internal val Agua = Product("agua", "Agua", "", Money(190_000), true, emptyList())

internal val MilanesaLine = OrderLine(Milanesa, mapOf("guarnicion" to "pure"), "", 2)
internal val AguaLine = OrderLine(Agua, emptyMap(), "", 1)

internal fun placedOrder(
    id: Long = 7,
    status: OrderStatus = OrderStatus.RECEIVED,
    isPickup: Boolean = false,
    rejectReason: String? = null,
) = PlacedOrder(
    id = id,
    status = status,
    isPickup = isPickup,
    address = "San Martín 124".takeUnless { isPickup },
    phone = "000 000-0000",
    tender = null,
    lines = listOf(PlacedLine("mila", "Milanesa", 2, Money(1_050_000), listOf("Puré"), null)),
    subtotal = Money(2_100_000),
    deliveryFee = Money(120_000),
    total = Money(2_220_000),
    rejectReason = rejectReason,
)

internal object Accounts {
    const val CUSTOMER_EMAIL = "cliente@example.com"
    const val OTHER_EMAIL = "otra@example.com"
}
