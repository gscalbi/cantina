package ar.com.cfbc.cantina.core.data.notification

import kotlinx.serialization.Serializable
import kotlin.time.Duration.Companion.days

/**
 * Los estados que avisa el servidor, con el nombre en minúscula en `status`. Un pedido pasa por cada [step] una sola
 * vez.
 */
enum class OrderNoticeStatus(
    val step: Int,
) {
    RECEIVED(step = 0),
    IN_KITCHEN(step = 1),
    ON_THE_WAY(step = 2),
    READY_FOR_PICKUP(step = 2),
    DELIVERED(step = 3),
    REJECTED(step = 3),
    EXPIRED(step = 3),
    ;

    val isFinal: Boolean get() = step == DELIVERED.step
}

/**
 * Lo último que se supo de un pedido por los avisos.
 *
 * @property session el ingreso al que se lo mandaron: con otro no se muestra.
 * @property title el texto del servidor. El seguimiento usa los suyos y este queda para un pedido que no siguió.
 * @property orderedAt cuándo se hizo, en milisegundos.
 * @property receivedAt cuándo llegó el mensaje, en milisegundos.
 * @property isShown `false` mientras el teléfono no deje mostrarlo.
 */
@Serializable
data class OrderNotice(
    val session: String,
    val orderId: Long,
    val status: OrderNoticeStatus,
    val title: String,
    val body: String,
    val orderedAt: Long,
    val receivedAt: Long,
    val isShown: Boolean = false,
)

/** Firebase guarda un mensaje una hora: pasado un día ya no puede llegar uno atrasado de ese pedido. */
private val Memory = 1.days

/** La lista con [notice] en lugar del anterior de su pedido, o `null` si el mensaje es repetido o llegó tarde. */
internal fun List<OrderNotice>.advancedBy(notice: OrderNotice): List<OrderNotice>? {
    val previous = find { it.session == notice.session && it.orderId == notice.orderId }
    if (previous != null && previous.status.step >= notice.status.step) return null
    return filter { it != previous && notice.receivedAt - it.receivedAt < Memory.inWholeMilliseconds } + notice
}
