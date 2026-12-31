package ar.com.cfbc.cantina.feature.menu.presentation.confirm

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import ar.com.cfbc.cantina.core.designsystem.DishArt
import ar.com.cfbc.cantina.core.domain.ContactKind
import ar.com.cfbc.cantina.core.domain.SavedContact
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.menu.presentation.order.OrderLineUi

/**
 * [sendError] es el aviso de que el pedido no salió: los datos cargados siguen ahí. [changes] reemplaza el formulario
 * cuando cambió un precio o se agotó algo.
 *
 * [addresses] y [phones] son lo guardado en la cuenta, o `null` si no se sabe. Lo elegido de ahí se ve en un renglón;
 * con [isTypingAddress] o [isTypingPhone], o sin nada guardado, se escribe. [picker] es la lista abierta.
 */
@Stable
data class ConfirmState(
    val lines: List<OrderLineUi> = emptyList(),
    val isPickup: Boolean = false,
    val isLoadingContacts: Boolean = true,
    val addresses: List<SavedContact>? = null,
    val phones: List<SavedContact>? = null,
    val address: String = "",
    val instructions: String = "",
    val isTypingAddress: Boolean = false,
    val phone: String = "",
    val isTypingPhone: Boolean = false,
    val savesForNext: Boolean = true,
    val picker: ContactKind? = null,
    val tender: String = "",
    val acceptsMercadoPago: Boolean = false,
    val payOnline: Boolean = false,
    val addressError: UiText? = null,
    val phoneError: UiText? = null,
    val tenderHint: UiText? = null,
    val tenderError: UiText? = null,
    val formattedSubtotal: String = "",
    val formattedFee: String = "",
    val formattedTotal: String = "",
    val isSubmitting: Boolean = false,
    val sendError: UiText? = null,
    val changes: OrderChangesUi? = null,
)

/** Lo que cambió entre el pedido armado y la carta de ahora. */
@Stable
data class OrderChangesUi(
    val changed: List<ChangedLineUi> = emptyList(),
    val remaining: List<OrderLineUi> = emptyList(),
    val formattedFee: String = "",
    val formattedPreviousTotal: String = "",
    val formattedNewTotal: String = "",
)

/** [formattedNewUnitPrice] es `null` cuando se agotó: se quita del pedido. */
@Immutable
data class ChangedLineUi(
    val productId: String,
    val name: String,
    val dish: DishArt?,
    val options: String,
    val formattedPreviousUnitPrice: String,
    val formattedNewUnitPrice: String?,
)
