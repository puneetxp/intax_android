package `in`.intax.app.data.network

class IntaxApiException(
    override val message: String,
    val statusCode: Int = 0
) : Exception(message)
