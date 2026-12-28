package ar.com.cfbc.cantina.feature.menu.presentation

import ar.com.cfbc.cantina.core.domain.Account
import ar.com.cfbc.cantina.core.domain.AccountError
import ar.com.cfbc.cantina.core.domain.AccountRemoteDataSource
import ar.com.cfbc.cantina.core.domain.AuthSession
import ar.com.cfbc.cantina.core.domain.ContactKind
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.NotificationStatus
import ar.com.cfbc.cantina.core.domain.PushNotifications
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.Role
import ar.com.cfbc.cantina.core.domain.SavedContact
import ar.com.cfbc.cantina.core.domain.SessionStorage
import ar.com.cfbc.cantina.core.domain.SignInProvider
import ar.com.cfbc.cantina.feature.menu.domain.OnlinePayment
import ar.com.cfbc.cantina.feature.menu.domain.OptionGroup
import ar.com.cfbc.cantina.feature.menu.domain.OrderLine
import ar.com.cfbc.cantina.feature.menu.domain.OrderRemoteDataSource
import ar.com.cfbc.cantina.feature.menu.domain.OrderStatus
import ar.com.cfbc.cantina.feature.menu.domain.OrderSubmission
import ar.com.cfbc.cantina.feature.menu.domain.PlacedLine
import ar.com.cfbc.cantina.feature.menu.domain.PlacedOrder
import ar.com.cfbc.cantina.feature.menu.domain.Product
import ar.com.cfbc.cantina.feature.menu.domain.ProductOption
import ar.com.cfbc.cantina.feature.menu.domain.RefundStatus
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
    var failWrites = false

    override fun read(owner: String) = values[owner]

    override fun write(
        owner: String,
        value: String?,
    ): Boolean {
        if (failWrites) return false
        if (value == null) values.remove(owner) else values[owner] = value
        return true
    }
}

internal fun sessionOf(
    userId: Long,
    email: String = Accounts.EMAIL,
) = AuthSession("session-$userId", "access", "refresh", email, Role.CUSTOMER, SignInProvider.DEVELOPMENT, userId)

internal class FakeSessionStorage(
    userId: Long? = Accounts.CUSTOMER_ID,
) : SessionStorage {
    private val _session = MutableStateFlow(userId?.let { sessionOf(it) })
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

    fun signInAs(
        userId: Long?,
        email: String = Accounts.EMAIL,
    ) {
        _session.value = userId?.let { sessionOf(it, email) }
    }
}

/** El servidor falso: contesta lo que se le encoló y recuerda cada envío. */
internal class FakeOrderRemoteDataSource : OrderRemoteDataSource {
    val submissions = mutableListOf<OrderSubmission>()
    val createResults = ArrayDeque<Result<PlacedOrder, SubmitOrderError>>()
    val getResults = ArrayDeque<Result<PlacedOrder, DataError.Network>>()
    val findResults = ArrayDeque<Result<PlacedOrder?, DataError.Network>>()
    val lookups = mutableListOf<String>()
    var getCalls = 0
        private set

    override suspend fun create(submission: OrderSubmission): Result<PlacedOrder, SubmitOrderError> {
        submissions += submission
        return createResults.removeFirst()
    }

    override suspend fun openCheckout(orderId: Long): Result<PlacedOrder, DataError.Network> = get(orderId)

    override suspend fun payInCash(
        orderId: Long,
        tender: Money?,
    ): Result<PlacedOrder, DataError.Network> = get(orderId)

    override suspend fun findByKey(idempotencyKey: String): Result<PlacedOrder?, DataError.Network> {
        lookups += idempotencyKey
        return findResults.removeFirst()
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
    payment: OnlinePayment? = null,
    refund: RefundStatus? = null,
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
    payment = payment,
    refund = refund,
)

/** Guarda como el servidor: suma a la lista y deja como predeterminado al primero. */
internal class FakeAccountRemoteDataSource : AccountRemoteDataSource {
    var account = Account("Inés", "Rodríguez", Accounts.EMAIL, emptyList(), emptyList())
    var getError: AccountError? = null
    var saveError: AccountError? = null

    override suspend fun get(sessionId: String): Result<Account, AccountError> =
        getError?.let { Result.Failure(it) } ?: Result.Success(account)

    override suspend fun save(
        sessionId: String,
        kind: ContactKind,
        contact: SavedContact,
    ): Result<Account, AccountError> {
        saveError?.let { return Result.Failure(it) }
        val list = account.contacts(kind)
        val saved = list + contact.copy(id = list.size + 1L, isDefault = list.isEmpty())
        account =
            if (kind == ContactKind.ADDRESS) account.copy(addresses = saved) else account.copy(phones = saved)
        return Result.Success(account)
    }

    override suspend fun rename(
        sessionId: String,
        firstName: String,
        lastName: String,
    ) = error("no se usa")

    override suspend fun remove(
        sessionId: String,
        kind: ContactKind,
        id: Long,
    ) = error("no se usa")

    override suspend fun delete(sessionId: String) = error("no se usa")
}

internal object Accounts {
    const val CUSTOMER_ID = 1L
    const val OTHER_ID = 2L
    const val CUSTOMER_OWNER = "1"

    /** El mismo correo lo pueden tener dos usuarios del servidor, uno después de otro. */
    const val EMAIL = "cliente@example.com"
}

internal class FakePushNotifications(
    initial: NotificationStatus = NotificationStatus.ENABLED,
) : PushNotifications {
    override val status = MutableStateFlow(initial)
    override val newToken = MutableStateFlow<String?>(null)
    override var isRegistered = false

    override fun refresh() = Unit

    override fun markAsked() = Unit

    override suspend fun token(): String? = null

    override suspend fun deleteToken() = true

    override fun dismissAll() = Unit
}
