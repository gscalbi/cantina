package ar.com.cfbc.cantina.feature.menuedit.presentation

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.presentation.UiText
import ar.com.cfbc.cantina.feature.menuedit.domain.EditableCategory
import ar.com.cfbc.cantina.feature.menuedit.domain.EditableMenu
import ar.com.cfbc.cantina.feature.menuedit.domain.EditableProduct
import ar.com.cfbc.cantina.feature.menuedit.domain.MenuEditRemoteDataSource
import ar.com.cfbc.cantina.feature.menuedit.domain.ProductEdit
import ar.com.cfbc.cantina.feature.menuedit.domain.Shop
import kotlinx.coroutines.CompletableDeferred

/** Guarda lo que recibe y responde como el servidor: solo acepta la versión vigente. */
class FakeMenuEditRemoteDataSource : MenuEditRemoteDataSource {
    var menu =
        EditableMenu(
            isOpen = true,
            deliveryFee = Money(120_000),
            version = 1,
            categories =
                listOf(
                    EditableCategory(
                        "bebidas",
                        "Bebidas",
                        listOf(
                            EditableProduct(
                                id = "agua",
                                name = "Agua",
                                description = "Mineral",
                                price = Money(160_000),
                                inStock = true,
                                version = 1,
                                optionPrices = emptyList(),
                                hasExtras = false,
                            ),
                        ),
                    ),
                ),
        )
    var failure: DataError.Network? = null
    var loadFailure: DataError.Network? = null

    /** Si está, un cambio de la cantina espera a que se complete: la respuesta llega después de otros cambios. */
    var shopGate: CompletableDeferred<Unit>? = null
    var menuGate: CompletableDeferred<Unit>? = null
    val edits = mutableListOf<Triple<String, Long, ProductEdit>>()
    val fees = mutableListOf<Money>()

    override suspend fun getMenu(): Result<EditableMenu, DataError.Network> {
        val snapshot = menu
        menuGate?.await()
        return loadFailure?.let { Result.Failure(it) } ?: Result.Success(snapshot)
    }

    override suspend fun setOpen(
        isOpen: Boolean,
        version: Long,
    ): Result<Shop, DataError.Network> = changeShop(version) { it.copy(isOpen = isOpen) }

    override suspend fun setDeliveryFee(
        fee: Money,
        version: Long,
    ): Result<Shop, DataError.Network> {
        fees += fee
        return changeShop(version) { it.copy(deliveryFee = fee) }
    }

    private suspend fun changeShop(
        version: Long,
        change: (EditableMenu) -> EditableMenu,
    ): Result<Shop, DataError.Network> {
        shopGate?.await()
        return when {
            failure != null -> {
                Result.Failure(failure!!)
            }

            version != menu.version -> {
                Result.Failure(DataError.Network.CONFLICT)
            }

            else -> {
                menu = change(menu).copy(version = version + 1)
                Result.Success(Shop(menu.isOpen, menu.deliveryFee, menu.version))
            }
        }
    }

    override suspend fun editProduct(
        id: String,
        version: Long,
        edit: ProductEdit,
    ): Result<EditableProduct, DataError.Network> {
        edits += Triple(id, version, edit)
        val current = menu.categories.flatMap { it.products }.first { it.id == id }
        return when {
            failure != null -> {
                Result.Failure(failure!!)
            }

            version != current.version -> {
                Result.Failure(DataError.Network.CONFLICT)
            }

            else -> {
                val saved =
                    current.copy(
                        name = edit.name ?: current.name,
                        description = edit.description ?: current.description,
                        price = edit.price ?: current.price,
                        optionPrices =
                            current.optionPrices.map {
                                it.copy(price = edit.optionPrices?.getValue(it.optionId) ?: it.price)
                            },
                        inStock = edit.inStock ?: current.inStock,
                        version = version + 1,
                    )
                menu = menu.copy(categories = menu.categories.map { it.copy(products = listOf(saved)) })
                Result.Success(saved)
            }
        }
    }

    /** Otra cuenta de la cantina cambia el producto: la versión que vio esta pantalla queda vieja. */
    fun changeBehindTheScenes(
        id: String,
        description: String? = null,
    ) {
        val current = menu.categories.flatMap { it.products }.first { it.id == id }
        val changed = current.copy(description = description ?: current.description, version = current.version + 1)
        menu = menu.copy(categories = menu.categories.map { it.copy(products = listOf(changed)) })
    }
}

internal fun UiText?.resource() = this as UiText.Resource
