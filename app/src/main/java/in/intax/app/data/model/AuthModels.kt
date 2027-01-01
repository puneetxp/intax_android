package `in`.intax.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class LoginUser(
    @Serializable(with = FlexibleIntSerializer::class)
    val id: Int = 0,
    val name: String = "",
    val email: String = "",
    val roles: List<String> = emptyList()
) {
    val isAdmin: Boolean
        get() = roles.any { it.equals("isuper", ignoreCase = true) || it.equals("admin", ignoreCase = true) }

    val isManager: Boolean
        get() = isAdmin || roles.any { it.equals("manager", ignoreCase = true) }
}

@Serializable
data class LoginRequest(
    val email: String,
    val password: String
)

@Serializable
data class RegisterRequest(
    val name: String,
    val email: String,
    val password: String,
    val company: String? = null,
    val phone: String? = null
)

@Serializable
data class ProfileUpdateRequest(
    val name: String? = null,
    val password: String? = null
)
