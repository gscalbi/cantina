package ar.com.cfbc.cantina.server.database

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.sql.Connection
import java.sql.ResultSet
import java.sql.Timestamp
import javax.sql.DataSource
import kotlin.time.Instant
import kotlin.time.toJavaInstant

suspend fun <T> DataSource.transaction(block: Connection.() -> T): T =
    withContext(Dispatchers.IO) {
        connection.use { connection ->
            connection.autoCommit = false
            connection.block().also { connection.commit() }
        }
    }

fun Instant.timestamp(): Timestamp = Timestamp.from(toJavaInstant())

fun Connection.prepare(
    sql: String,
    vararg params: Any?,
) = prepareStatement(sql).apply { params.forEachIndexed { index, value -> setObject(index + 1, value) } }

fun Connection.update(
    sql: String,
    vararg params: Any?,
): Int = prepare(sql, *params).use { it.executeUpdate() }

fun <T> Connection.query(
    sql: String,
    vararg params: Any?,
    map: ResultSet.() -> T,
): List<T> =
    prepare(sql, *params).use { statement ->
        statement.executeQuery().use { rows -> buildList { while (rows.next()) add(rows.map()) } }
    }

fun Connection.queryLong(
    sql: String,
    vararg params: Any?,
): Long? = query(sql, *params) { getLong(1) }.firstOrNull()
