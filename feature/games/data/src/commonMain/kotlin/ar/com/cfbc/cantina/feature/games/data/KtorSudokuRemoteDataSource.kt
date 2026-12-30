package ar.com.cfbc.cantina.feature.games.data

import ar.com.cfbc.cantina.core.data.networking.requireSession
import ar.com.cfbc.cantina.core.data.networking.safeCall
import ar.com.cfbc.cantina.core.domain.DataError
import ar.com.cfbc.cantina.core.domain.Result
import ar.com.cfbc.cantina.core.domain.map
import ar.com.cfbc.cantina.feature.games.domain.FinishedSudoku
import ar.com.cfbc.cantina.feature.games.domain.ScoredSudoku
import ar.com.cfbc.cantina.feature.games.domain.StartedSudoku
import ar.com.cfbc.cantina.feature.games.domain.SudokuLevel
import ar.com.cfbc.cantina.feature.games.domain.SudokuPoints
import ar.com.cfbc.cantina.feature.games.domain.SudokuRemoteDataSource
import ar.com.cfbc.cantina.feature.games.domain.SudokuTimes
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody

class KtorSudokuRemoteDataSource(
    private val httpClient: HttpClient,
) : SudokuRemoteDataSource {
    override suspend fun start(
        sessionId: String,
        level: SudokuLevel,
    ): Result<StartedSudoku, DataError.Network> =
        safeCall<SudokuGameDto> {
            httpClient.post("/games/sudoku/games") {
                requireSession(sessionId)
                setBody(StartSudokuRequest(level.code))
            }
        }.map { it.toStartedSudoku() }

    override suspend fun finish(
        sessionId: String,
        game: FinishedSudoku,
    ): Result<ScoredSudoku, DataError.Network> =
        safeCall<SudokuResultDto> {
            httpClient.post("/games/sudoku/games/${game.gameId}/finish") {
                requireSession(sessionId)
                setBody(game.toRequest())
            }
        }.map { it.toScoredSudoku() }

    override suspend fun times(
        sessionId: String,
        level: SudokuLevel,
    ): Result<SudokuTimes, DataError.Network> =
        safeCall<SudokuTimesDto> {
            httpClient.get("/games/sudoku/times") {
                requireSession(sessionId)
                parameter("level", level.code)
            }
        }.map { it.toSudokuTimes() }

    override suspend fun points(
        sessionId: String,
        month: String?,
    ): Result<SudokuPoints, DataError.Network> =
        safeCall<SudokuPointsDto> {
            httpClient.get("/games/sudoku/points") {
                requireSession(sessionId)
                parameter("month", month)
            }
        }.map { it.toSudokuPoints() }
}
