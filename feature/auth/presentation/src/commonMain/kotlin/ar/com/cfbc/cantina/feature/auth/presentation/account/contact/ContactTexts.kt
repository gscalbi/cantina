package ar.com.cfbc.cantina.feature.auth.presentation.account.contact

import ar.com.cfbc.cantina.feature.auth.domain.ContactKind
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.Res
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_addresses
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.account_phones
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.address_back
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.address_remove
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.address_remove_question
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.address_save
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.address_street
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.address_title
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.address_use_default
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.addresses_add
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.addresses_back
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.addresses_default
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.addresses_empty
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.phone_back
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.phone_number
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.phone_remove
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.phone_remove_question
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.phone_save
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.phone_title
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.phone_use_default
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.phones_add
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.phones_back
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.phones_default
import ar.com.cfbc.cantina.feature.auth.presentation.generated.resources.phones_empty
import org.jetbrains.compose.resources.StringResource

/** Los mismos pasos con las palabras de cada lista: «una dirección», «un teléfono». */
internal class ContactTexts(
    val listTitle: StringResource,
    val empty: StringResource,
    val add: StringResource,
    val default: StringResource,
    val backToList: StringResource,
    val title: StringResource,
    val value: StringResource,
    val useAsDefault: StringResource,
    val save: StringResource,
    val remove: StringResource,
    val removeQuestion: StringResource,
    val backToEdit: StringResource,
)

internal val ContactKind.texts: ContactTexts
    get() =
        when (this) {
            ContactKind.ADDRESS -> AddressTexts
            ContactKind.PHONE -> PhoneTexts
        }

private val AddressTexts =
    ContactTexts(
        listTitle = Res.string.account_addresses,
        empty = Res.string.addresses_empty,
        add = Res.string.addresses_add,
        default = Res.string.addresses_default,
        backToList = Res.string.addresses_back,
        title = Res.string.address_title,
        value = Res.string.address_street,
        useAsDefault = Res.string.address_use_default,
        save = Res.string.address_save,
        remove = Res.string.address_remove,
        removeQuestion = Res.string.address_remove_question,
        backToEdit = Res.string.address_back,
    )

private val PhoneTexts =
    ContactTexts(
        listTitle = Res.string.account_phones,
        empty = Res.string.phones_empty,
        add = Res.string.phones_add,
        default = Res.string.phones_default,
        backToList = Res.string.phones_back,
        title = Res.string.phone_title,
        value = Res.string.phone_number,
        useAsDefault = Res.string.phone_use_default,
        save = Res.string.phone_save,
        remove = Res.string.phone_remove,
        removeQuestion = Res.string.phone_remove_question,
        backToEdit = Res.string.phone_back,
    )
