package ar.com.cfbc.cantina.feature.menuedit.presentation

import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Money
import ar.com.cfbc.cantina.core.domain.Result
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
            version = 1,
            categories =
                listOf(
                    EditableCategory(
                        "bebidas",
                        "Bebidas",
                        listOf(EditableProduct("agua", "Agua", "Mineral", Money(160_000), true, version = 1)),
                    ),
                ),
        )
    var failure: DataError.Network? = null

    /** Si está, `setOpen` espera a que se complete: la respuesta llega después de otros cambios. */
    var shopGate: CompletableDeferred<Unit>? = null
    var menuGate: CompletableDeferred<Unit>? = null
    val edits = mutableListOf<Triple<String, Long, ProductEdit>>()

    override suspend fun getMenu(): Result<EditableMenu, DataError.Network> {
        val snapshot = menu
        menuGate?.await()
        return Result.Success(snapshot)
    }

    override suspend fun setOpen(
        isOpen: Boolean,
        version: Long,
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
                menu = menu.copy(isOpen = isOpen, version = version + 1)
                Result.Success(Shop(menu.isOpen, menu.version))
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
