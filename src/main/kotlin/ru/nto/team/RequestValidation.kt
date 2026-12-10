package ru.nto.team

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

class FieldValidationException(
    val errors: Map<String, String>
) : RuntimeException("Validation failed")

data class ValidatedCreateRequest(
    val fullName: String,
    val phone: String,
    val organization: String?,
    val purpose: String,
    val validFrom: LocalDateTime,
    val validTo: LocalDateTime
)

data class ValidatedDecision(
    val status: RequestStatus,
    val comment: String?
)

object RequestValidation {

    private val dateFormatter =
        DateTimeFormatter
            .ofPattern("uuuu-MM-dd'T'HH:mm:ss", Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT)

    private val datePattern =
        Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}")

    private val phonePattern =
        Regex("\\+7[0-9]{10}")

    fun validateCreate(
        body: CreateRequestBody,
        now: LocalDateTime
    ): ValidatedCreateRequest {

        val errors = linkedMapOf<String, String>()

        val fullName = body.fullName?.trim().orEmpty()
        val phone = body.phone?.trim().orEmpty()
        val organization = body.organization?.trim()
            ?.takeIf { it.isNotEmpty() }
        val purpose = body.purpose?.trim().orEmpty()
        val validFromText = body.validFrom?.trim().orEmpty()
        val validToText = body.validTo?.trim().orEmpty()

        if (fullName.isEmpty()) {
            errors["fullName"] = "Full name is required"
        } else if (fullName.length !in 5..150) {
            errors["fullName"] = "Full name must contain 5 to 150 characters"
        }

        if (phone.isEmpty()) {
            errors["phone"] = "Phone is required"
        } else if (!phonePattern.matches(phone)) {
            errors["phone"] = "Phone must contain +7 and 10 digits"
        }

        if (organization != null && organization.length > 150) {
            errors["organization"] = "Organization must not exceed 150 characters"
        }

        if (purpose.isEmpty()) {
            errors["purpose"] = "Purpose is required"
        } else if (purpose.length !in 5..200) {
            errors["purpose"] = "Purpose must contain 5 to 200 characters"
        }
        val validFrom = parseDate(validFromText)

        if (validFromText.isEmpty()) {
            errors["validFrom"] = "Valid from is required"
        } else if (validFrom == null) {
            errors["validFrom"] = "Invalid date format"
        } else if (validFrom < now) {
            errors["validFrom"] = "Start time must not be in the past"
        }

        val validTo = parseDate(validToText)

        if (validToText.isEmpty()) {
            errors["validTo"] = "Valid to is required"
        } else if (validTo == null) {
            errors["validTo"] = "Invalid date format"
        }

        if (validFrom != null && validTo != null) {

            if (validTo <= validFrom) {
                errors["validTo"] = "End time must be later than start time"
            }

            if (validFrom.toLocalDate() != validTo.toLocalDate()) {
                errors["validTo"] = "Dates must belong to the same calendar day"
            }
        }

        if (errors.isNotEmpty()) {
            throw FieldValidationException(errors)
        }

        return ValidatedCreateRequest(
            fullName = fullName,
            phone = phone,
            organization = organization,
            purpose = purpose,
            validFrom = requireNotNull(validFrom),
            validTo = requireNotNull(validTo)
        )
    }

    fun validateDecision(
        body: DecisionBody
    ): ValidatedDecision {

        val errors = linkedMapOf<String, String>()

        val statusText = body.status?.trim().orEmpty()
        val commentText = body.comment?.trim()

        val status = when (statusText) {
            "APPROVED" -> RequestStatus.APPROVED
            "REJECTED" -> RequestStatus.REJECTED
            else -> null
        }

        if (status == null) {
            errors["status"] = "Status must be APPROVED or REJECTED"
        }

        if (status == RequestStatus.REJECTED) {
            if (commentText.isNullOrEmpty()) {
                errors["comment"] = "Comment is required"
            } else if (commentText.length !in 1..500) {
                errors["comment"] = "Comment must contain 1 to 500 characters"
            }
        }

        if (errors.isNotEmpty()) {
            throw FieldValidationException(errors)
        }

        return ValidatedDecision(
            status = requireNotNull(status),
            comment = if (status == RequestStatus.REJECTED) {
                commentText
            } else {
                null
            }
        )
    }

    private fun parseDate(value: String): LocalDateTime? {
        if (!datePattern.matches(value)) {
            return null
        }

        return try {
            LocalDateTime.parse(value, dateFormatter)
        } catch (exception: Exception) {
            null
        }
    }
}
