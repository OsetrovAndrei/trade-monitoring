package app.trademonitoring.core.common

import kotlin.coroutines.cancellation.CancellationException

/**
 * Outcome of an operation that can fail in an expected way (network, storage).
 * This is not `kotlin.Result`: it keeps the error as a value and never throws on `getOrThrow`-style access.
 */
sealed interface Result<out T> {
    data class Success<out T>(val value: T) : Result<T>
    data class Failure(val error: Throwable) : Result<Nothing>
}

fun <T> Result<T>.getOrNull(): T? = (this as? Result.Success)?.value

fun <T> Result<T>.errorOrNull(): Throwable? = (this as? Result.Failure)?.error

inline fun <T, R> Result<T>.map(transform: (T) -> R): Result<R> = when (this) {
    is Result.Success -> Result.Success(transform(value))
    is Result.Failure -> this
}

inline fun <T, R> Result<T>.fold(onSuccess: (T) -> R, onFailure: (Throwable) -> R): R = when (this) {
    is Result.Success -> onSuccess(value)
    is Result.Failure -> onFailure(error)
}

/** Runs [block] and wraps its result. [CancellationException] is rethrown so coroutine cancellation still works. */
inline fun <T> resultOf(block: () -> T): Result<T> = try {
    Result.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.Failure(e)
}
