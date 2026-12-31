package ar.com.cfbc.cantina.feature.menuedit.presentation.list

import ar.com.cfbc.cantina.core.presentation.format
import ar.com.cfbc.cantina.feature.menuedit.domain.EditableCategory
import ar.com.cfbc.cantina.feature.menuedit.domain.EditableProduct
import ar.com.cfbc.cantina.feature.menuedit.presentation.toDishArt

internal fun EditableCategory.toEditCategoryUi(changing: Set<String>) =
    EditCategoryUi(id, name, products.map { it.toEditProductUi(isChanging = it.id in changing) })

internal fun EditableProduct.toEditProductUi(isChanging: Boolean) =
    EditProductUi(
        id = id,
        name = name,
        formattedPrice = price.format(),
        inStock = inStock,
        dish = id.toDishArt(),
        isChanging = isChanging,
        hasExtras = hasExtras,
    )
