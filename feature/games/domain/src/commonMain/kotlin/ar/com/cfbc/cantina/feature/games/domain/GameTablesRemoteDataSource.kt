package ar.com.cfbc.cantina.feature.games.domain

import ar.com.cfbc.cantina.core.domain.EmptyResult
import ar.com.cfbc.cantina.core.domain.Result

/**
 * Las mesas entre gente del club. Todo va atado a la sesión que lo empezó: si `sessionId` ya no es la vigente, no se
 * envía y falla como una sesión vencida.
 */
interface GameTablesRemoteDataSource {
    /** Las abiertas que esperan gente, sin la propia. Las que tienen código no están. */
    suspend fun openTables(sessionId: String): Result<List<OpenTable>, TableError>

    /** La mesa propia; `null` si no está en ninguna. */
    suspend fun current(sessionId: String): Result<ClubTable?, TableError>

    /** Espera a que [table] cambie. Sin novedades en un rato contesta `null`, y hay que volver a llamar. */
    suspend fun awaitChange(
        sessionId: String,
        table: ClubTable,
    ): Result<ClubTable?, TableError>

    /** Abre una mesa y se sienta. Con [withCode] solo entra quien tenga el código. */
    suspend fun open(
        sessionId: String,
        settings: TableSettings,
        withCode: Boolean,
    ): Result<ClubTable, TableError>

    suspend fun sit(
        sessionId: String,
        tableId: Long,
    ): Result<ClubTable, TableError>

    suspend fun sitWithCode(
        sessionId: String,
        code: String,
    ): Result<ClubTable, TableError>

    /** Vale para [table] como se la ve. Repetirlo, por ejemplo porque se perdió la respuesta, no lo hace dos veces. */
    suspend fun act(
        sessionId: String,
        table: ClubTable,
        action: TableAction,
    ): Result<ClubTable, TableError>

    /** Se levanta de una mesa que no está en juego. Si la abrió quien usa la app, se cierra. */
    suspend fun stand(
        sessionId: String,
        tableId: Long,
    ): EmptyResult<TableError>
}
