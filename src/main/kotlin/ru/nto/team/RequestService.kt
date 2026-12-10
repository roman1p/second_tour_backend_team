
package ru.nto.team

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDateTime

@Service
class RequestService(
    private val staffRepository: StaffRepository,
    private val requestRepository: PassRequestRepository,
    private val clock: Clock
) {

    @Transactional(readOnly = true)
    fun list(
        code: String,
        status: String?
    ): List<RequestListDto> {

        val staff = findStaff(code)

        val requestStatus = if (status == null) {
            null
        } else {
            try {
                RequestStatus.valueOf(status)
            } catch (exception: IllegalArgumentException) {
                throw ApiException(400, "Invalid status")
            }
        }

        val requests = if (requestStatus == null) {
            requestRepository.findAllByHostOrderByValidFromAscIdAsc(staff)
        } else {
            requestRepository.findAllByHostAndStatusOrderByValidFromAscIdAsc(
                staff,
                requestStatus
            )
        }

        return requests.map { request ->
            RequestListDto(
                id = request.id,
                fullName = request.fullName,
                validFrom = request.validFrom,
                validTo = request.validTo,
                status = request.status
            )
        }
    }

    @Transactional(readOnly = true)
    fun details(
        code: String,
        id: Long
    ): RequestDetailsDto {

        val staff = findStaff(code)
        val request = findOwnedRequest(staff, id)

        return toDetailsDto(request)
    }

    @Transactional
    fun create(
        code: String,
        body: CreateRequestBody
    ): RequestDetailsDto {
        val staff = findStaff(code)
        val now = LocalDateTime.now(clock)
        val validated = RequestValidation.validateCreate(body, now)
        val duplicate = requestRepository
            .existsByHostAndPhoneAndStatusInAndValidFromLessThanAndValidToGreaterThan(
                staff,
                validated.phone,
                listOf(RequestStatus.PENDING, RequestStatus.APPROVED),
                validated.validTo,
                validated.validFrom
            )

        if (duplicate) {
            throw ApiException(409, "Duplicate request")
        }
        val timestamp = now.withNano(0)

        val request = PassRequest(
            host = staff,
            fullName = validated.fullName,
            phone = validated.phone,
            organization = validated.organization,
            purpose = validated.purpose,
            validFrom = validated.validFrom,
            validTo = validated.validTo,
            status = RequestStatus.PENDING,
            comment = null,
            createdAt = timestamp,
            updatedAt = timestamp
        )

        val saved = requestRepository.save(request)

        return toDetailsDto(saved)
    }
    @Transactional
    fun cancel(
        code: String,
        id: Long
    ): RequestDetailsDto {

        val staff = findStaff(code)

        val request = findOwnedRequest(staff, id)

        if (request.status != RequestStatus.PENDING) {
            throw ApiException(409, "Invalid status transition")
        }

        request.status = RequestStatus.CANCELLED
        request.updatedAt = LocalDateTime.now(clock).withNano(0)

        val saved = requestRepository.save(request)

        return toDetailsDto(saved)
    }

    @Transactional
    fun decide(
        id: Long,
        body: DecisionBody
    ): RequestDetailsDto {

        val request = requestRepository.findById(id)
            .orElseThrow {
                ApiException(404, "Request not found")
            }

        val decision = RequestValidation.validateDecision(body)

        if (request.status != RequestStatus.PENDING) {
            throw ApiException(409, "Invalid status transition")
        }

        request.status = decision.status
        request.comment = decision.comment
        request.updatedAt = LocalDateTime.now(clock).withNano(0)

        val saved = requestRepository.save(request)

        return toDetailsDto(saved)
    }

    private fun findStaff(code: String): Staff {

        validateEmployeeCode(code)

        return staffRepository.findByCode(code)
            ?: throw ApiException(401, "Unauthorized")
    }

    private fun findOwnedRequest(
        staff: Staff,
        id: Long
    ): PassRequest {

        val request = requestRepository.findById(id)
            .orElseThrow {
                ApiException(404, "Request not found")
            }

        if (request.host.id != staff.id) {
            throw ApiException(404, "Request not found")
        }

        return request
    }

    private fun toDetailsDto(
        request: PassRequest
    ): RequestDetailsDto {

        return RequestDetailsDto(
            id = request.id,
            fullName = request.fullName,
            phone = request.phone,
            organization = request.organization,
            purpose = request.purpose,
            validFrom = request.validFrom,
            validTo = request.validTo,
            status = request.status,
            comment = request.comment,
            createdAt = request.createdAt,
            updatedAt = request.updatedAt
        )
    }
}
