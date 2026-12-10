
package ru.nto.team

import org.springframework.stereotype.Service


internal fun validateEmployeeCode(code: String) {
    if (!Regex("[A-Za-z0-9]{4}").matches(code)) {
        throw ApiException(400, "Invalid code format")
    }
}

@Service
class StaffService(
    private val staffRepository: StaffRepository
) {

    fun profile(code: String): ProfileDto {

        validateEmployeeCode(code)

        val staff = staffRepository.findByCode(code)
            ?: throw ApiException(401, "Unauthorized")

        return ProfileDto(
            name = staff.fullName
        )
    }
}
