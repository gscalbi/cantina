package ar.com.cfbc.cantina.feature.menuedit.presentation.fee

import ar.com.cfbc.cantina.core.presentation.UiText

data class DeliveryFeeState(
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val isOffline: Boolean = false,
    val feeText: String = "",
    val feeError: UiText? = null,
    val isSaving: Boolean = false,
    val saveError: UiText? = null,
)
