package ar.com.cfbc.cantina.feature.games.presentation.setup

import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.feature.games.domain.ClubGame
import ar.com.cfbc.cantina.feature.games.domain.ClubTable
import ar.com.cfbc.cantina.feature.games.domain.OpenTable
import ar.com.cfbc.cantina.feature.games.domain.TableAction
import ar.com.cfbc.cantina.feature.games.domain.TableError
import ar.com.cfbc.cantina.feature.games.domain.TableProblem
import ar.com.cfbc.cantina.feature.games.domain.TableSeat
import ar.com.cfbc.cantina.feature.games.domain.TableSettings
import ar.com.cfbc.cantina.feature.games.domain.TableStatus
import ar.com.cfbc.cantina.feature.games.presentation.club.FakeClubTable

/** Un servidor donde se abre una mesa o se sienta en una que espera. */
internal class OpeningServer : FakeClubTable() {
    val opened = mutableListOf<TableSettings>()
    var hasCode = false
        private set
    val satAt = mutableListOf<Long>()
    var waiting = emptyList<OpenTable>()
    var refusal: TableProblem? = null

    override val table: ClubTable
        get() =
            ClubTable(
                id = 7,
                version = version,
                settings = opened.lastOrNull() ?: TableSettings(ClubGame.TRUCO, target = 30),
                code = null,
                status = TableStatus.WAITING,
                seats = listOf(TableSeat("Ana")),
                isOpener = true,
            )

    override fun play(action: TableAction) = error("no se usa")

    override suspend fun openTables(sessionId: String) = Result.Success(waiting)

    override suspend fun sit(
        sessionId: String,
        tableId: Long,
    ): Result<ClubTable, TableError> {
        refusal?.let { return Result.Failure(TableError.Refused(it)) }
        satAt += tableId
        return Result.Success(table)
    }

    override suspend fun open(
        sessionId: String,
        settings: TableSettings,
        withCode: Boolean,
    ): Result<ClubTable, TableError> {
        refusal?.let { return Result.Failure(TableError.Refused(it)) }
        opened += settings
        hasCode = withCode
        return Result.Success(table)
    }
}
