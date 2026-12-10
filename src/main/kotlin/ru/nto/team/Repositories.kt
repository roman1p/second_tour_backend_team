package ru.nto.team

import org.springframework.data.jpa.repository.JpaRepository
import java.time.LocalDateTime

interface StaffRepository : JpaRepository<Staff, Long> {

    fun findByCode(code: String): Staff?
}

interface PassRequestRepository : JpaRepository<PassRequest, Long> {

    fun findAllByHostOrderByValidFromAscIdAsc(
        host: Staff
    ): List<PassRequest>

    fun findAllByHostAndStatusOrderByValidFromAscIdAsc(
        host: Staff,
        status: RequestStatus
    ): List<PassRequest>

    fun existsByHostAndPhoneAndStatusInAndValidFromLessThanAndValidToGreaterThan(
        host: Staff,
        phone: String,
        statuses: Collection<RequestStatus>,
        newValidTo: LocalDateTime,
        newValidFrom: LocalDateTime
    ): Boolean
}