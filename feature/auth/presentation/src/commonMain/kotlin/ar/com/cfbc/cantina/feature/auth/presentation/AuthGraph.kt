package ar.com.cfbc.cantina.feature.auth.presentation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import ar.com.cfbc.cantina.core.designsystem.DestinationFrame
import ar.com.cfbc.cantina.core.domain.ContactKind
import ar.com.cfbc.cantina.feature.auth.presentation.account.AccountRoot
import ar.com.cfbc.cantina.feature.auth.presentation.account.SaveFailedScreen
import ar.com.cfbc.cantina.feature.auth.presentation.account.contact.ContactRoot
import ar.com.cfbc.cantina.feature.auth.presentation.account.contact.ContactsRoot
import ar.com.cfbc.cantina.feature.auth.presentation.account.contact.RemoveContactRoot
import ar.com.cfbc.cantina.feature.auth.presentation.account.delete.DeleteAccountRoot
import ar.com.cfbc.cantina.feature.auth.presentation.account.name.AccountNameRoot
import ar.com.cfbc.cantina.feature.auth.presentation.signin.SignInPurpose
import ar.com.cfbc.cantina.feature.auth.presentation.signin.SignInRoot

/** NAV-2 y NAV-3: qué pasa después de ingresar o de eliminar la cuenta lo decide quien arma la navegación. */
fun NavGraphBuilder.authGraph(
    navController: NavController,
    onSignedIn: () -> Unit,
    onAccountDeleted: () -> Unit,
    onNotificationsClick: () -> Unit,
    accountFrame: DestinationFrame,
) {
    composable<SignInRoute> { entry ->
        val route = entry.toRoute<SignInRoute>()
        SignInRoot(
            purpose = SignInPurpose.ORDER,
            onBackClick = { navController.popBackStack() },
            onSignedIn = onSignedIn,
            itemCount = route.itemCount,
            formattedTotal = route.formattedTotal,
        )
    }
    composable<GamesSignInRoute> { entry ->
        val isForScores = entry.toRoute<GamesSignInRoute>().isForScores
        val back: () -> Unit = { navController.popBackStack() }
        SignInRoot(
            purpose = if (isForScores) SignInPurpose.SCORES else SignInPurpose.TABLES,
            onBackClick = back,
            onSignedIn = back,
        )
    }
    composable<AccountRoute> {
        accountFrame { reselections, contentPadding ->
            AccountRoot(
                reselections = reselections,
                contentPadding = contentPadding,
                onEditNameClick = { navController.navigate(AccountNameRoute) },
                onContactsClick = { navController.navigate(ContactsRoute(isAddress = it == ContactKind.ADDRESS)) },
                onNotificationsClick = onNotificationsClick,
                onDeleteAccountClick = { navController.navigate(DeleteAccountRoute) },
            )
        }
    }
    accountEditing(navController)
    composable<DeleteAccountRoute> {
        DeleteAccountRoot(onBackClick = { navController.popBackStack() }, onDeleted = onAccountDeleted)
    }
}

private fun NavGraphBuilder.accountEditing(navController: NavController) {
    val back: () -> Unit = { navController.popBackStack() }
    val showSaveFailed = { navController.navigate(SaveFailedRoute) }
    composable<AccountNameRoute> {
        AccountNameRoot(onBackClick = back, onSaveFailed = showSaveFailed)
    }
    composable<ContactsRoute> { entry ->
        val isAddress = entry.toRoute<ContactsRoute>().isAddress
        ContactsRoot(
            kind = contactKind(isAddress),
            onBackClick = back,
            onContactClick = { id -> navController.navigate(ContactRoute(isAddress, id)) },
            onSaveFailed = showSaveFailed,
        )
    }
    composable<ContactRoute> { entry ->
        val route = entry.toRoute<ContactRoute>()
        ContactRoot(
            kind = contactKind(route.isAddress),
            id = route.id,
            onBackClick = back,
            onRemoveClick = { id -> navController.navigate(RemoveContactRoute(route.isAddress, id)) },
            onSaveFailed = showSaveFailed,
        )
    }
    composable<RemoveContactRoute> { entry ->
        val route = entry.toRoute<RemoveContactRoute>()
        RemoveContactRoot(
            kind = contactKind(route.isAddress),
            id = route.id,
            onBackClick = back,
            onRemoved = { navController.popBackStack<ContactsRoute>(inclusive = false) },
            onSaveFailed = showSaveFailed,
        )
    }
    composable<SaveFailedRoute> { SaveFailedScreen(onBackClick = back) }
}
