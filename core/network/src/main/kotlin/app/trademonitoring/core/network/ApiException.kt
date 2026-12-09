package app.trademonitoring.core.network

/** The server answered with an HTTP error. [code] and [message] come from the contract's `ApiError` when it parses. */
class ApiException(
    val httpStatus: Int,
    val code: String,
    override val message: String,
) : RuntimeException("HTTP $httpStatus $code: $message")
