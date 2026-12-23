package io.github.macias34.inertia.conformance.routes

import io.github.macias34.inertia.conformance.RequestBody
import io.github.macias34.inertia.conformance.textOrNull
import jakarta.validation.Valid
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import tools.jackson.databind.JsonNode

private const val MINIMUM_NAME_LENGTH = 3
private const val NAME_IS_REQUIRED = "The name field is required."
private const val NAME_IS_TOO_SHORT = "The name must be at least 3 characters."
private const val NAME_HAS_INVALID_CHARACTERS = "The name contains invalid characters."
private const val EMAIL_IS_REQUIRED = "The email field is required."
private const val EMAIL_IS_INVALID = "The email must be a valid email address."
private const val EMAIL_FORMAT_IS_INCORRECT = "The email format is incorrect."
private const val AVATAR_IS_REQUIRED = "The avatar field is required."
private const val EXPRESS_EMAIL = """(?s).*\S+@\S+\.\S+.*"""

private val expressEmail = Regex(EXPRESS_EMAIL)

private fun RequestBody.nonEmptyText(name: String): String? = text(name)?.ifEmpty { null }

private fun RequestBody.nonBlankText(name: String): String? = text(name)?.ifBlank { null }

class NameForm(
    @field:NotNull(message = NAME_IS_REQUIRED)
    @field:Size(min = MINIMUM_NAME_LENGTH, message = NAME_IS_TOO_SHORT)
    val name: String?,
) {
    companion object {
        fun of(body: RequestBody): NameForm = NameForm(name = body.nonEmptyText("name"))
    }
}

class NameAndEmailForm(
    @field:NotNull(message = NAME_IS_REQUIRED)
    @field:Size(min = MINIMUM_NAME_LENGTH, message = NAME_IS_TOO_SHORT)
    val name: String?,
    @field:NotNull(message = EMAIL_IS_REQUIRED)
    @field:Pattern(regexp = EXPRESS_EMAIL, message = EMAIL_IS_INVALID)
    val email: String?,
) {
    companion object {
        fun of(body: RequestBody): NameAndEmailForm =
            NameAndEmailForm(name = body.nonEmptyText("name"), email = body.nonEmptyText("email"))
    }
}

fun NameAndEmailForm.everyErrorAsExpressListsIt(): Map<String, List<String>> {
    val nameIsMissing = name == null
    val nameIsTooShort = name != null && name.length < MINIMUM_NAME_LENGTH
    val emailIsMissing = email == null
    val emailIsInvalid = email != null && !email.matches(expressEmail)

    return buildMap {
        if (nameIsMissing) put(key = "name", value = listOf(NAME_IS_REQUIRED))
        if (nameIsTooShort) put(key = "name", value = listOf(NAME_IS_TOO_SHORT, NAME_HAS_INVALID_CHARACTERS))
        if (emailIsMissing) put(key = "email", value = listOf(EMAIL_IS_REQUIRED))
        if (emailIsInvalid) put(key = "email", value = listOf(EMAIL_IS_INVALID, EMAIL_FORMAT_IS_INCORRECT))
    }
}

class CustomerEmail(
    @field:NotNull(message = EMAIL_IS_REQUIRED)
    @field:Pattern(regexp = EXPRESS_EMAIL, message = EMAIL_IS_INVALID)
    val email: String?,
)

class CustomerForm(@field:Valid val customer: CustomerEmail) {
    companion object {
        fun of(body: RequestBody): CustomerForm {
            val email = body.field("customer")?.get("email").textOrNull()?.ifEmpty { null }

            return CustomerForm(customer = CustomerEmail(email = email))
        }
    }
}

class NameAndAvatarForm(
    @field:NotNull(message = NAME_IS_REQUIRED)
    @field:Size(min = MINIMUM_NAME_LENGTH, message = NAME_IS_TOO_SHORT)
    val name: String?,
    @field:NotNull(message = AVATAR_IS_REQUIRED)
    val avatar: JsonNode?,
) {
    companion object {
        fun of(body: RequestBody): NameAndAvatarForm {
            val avatar = body.files?.values()?.firstOrNull { file -> file["fieldname"].textOrNull() == "avatar" }

            return NameAndAvatarForm(name = body.nonEmptyText("name"), avatar = avatar)
        }
    }
}

class FilledNameAndEmailForm(
    @field:NotNull(message = NAME_IS_REQUIRED)
    val name: String?,
    @field:NotNull(message = EMAIL_IS_REQUIRED)
    @field:Pattern(regexp = EXPRESS_EMAIL, message = EMAIL_IS_INVALID)
    val email: String?,
) {
    companion object {
        fun of(body: RequestBody): FilledNameAndEmailForm =
            FilledNameAndEmailForm(name = body.nonBlankText("name"), email = body.nonBlankText("email"))
    }
}

class ItemForm(
    @field:NotNull(message = NAME_IS_TOO_SHORT)
    @field:Size(min = MINIMUM_NAME_LENGTH, message = NAME_IS_TOO_SHORT)
    val name: String?,
)

class ItemsForm(val items: List<@Valid ItemForm> = emptyList())
