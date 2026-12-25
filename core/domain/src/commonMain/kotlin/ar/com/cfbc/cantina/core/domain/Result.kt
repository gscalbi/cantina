package ar.com.cfbc.cantina.core.domain

/** ERR-1: resultado de algo que puede fallar de forma esperable, con error tipado. */
sealed interface Result<out D, out E : Error> {
    data class Success<out D>(
        val data: D,
    ) : Result<D, Nothing>

    data class Failure<out E : Error>(
        val error: E,
    ) : Result<Nothing, E>
}

typealias EmptyResult<E> = Result<Unit, E>

inline fun <T, E : Error, R> Result<T, E>.map(transform: (T) -> R): Result<R, E> =
    when (this) {
        is Result.Success -> Result.Success(transform(data))
        is Result.Failure -> this
    }

fun <T, E : Error> Result<T, E>.asEmptyResult(): EmptyResult<E> = map { }

inline fun <T, E : Error> Result<T, E>.onSuccess(action: (T) -> Unit): Result<T, E> =
    also {
        if (it is Result.Success) action(it.data)
    }

/** ERR-6: no cambia lo que se devuelve. Para usar un dato de respaldo hay que devolverlo explícitamente. */
inline fun <T, E : Error> Result<T, E>.onFailure(action: (E) -> Unit): Result<T, E> =
    also {
        if (it is Result.Failure) action(it.error)
    }
