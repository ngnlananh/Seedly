package com.seedly.app.domain.usecase

import com.seedly.app.domain.repository.AuthRepository
import javax.inject.Inject

class SendPasswordResetEmailUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(email: String): Result<Unit> {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isBlank()) {
            return Result.failure(IllegalArgumentException("Vui lòng nhập email để đặt lại mật khẩu."))
        }
        if (!AuthValidation.isValidEmail(trimmedEmail)) {
            return Result.failure(IllegalArgumentException("Email không đúng định dạng."))
        }
        return authRepository.sendPasswordResetEmail(trimmedEmail)
    }
}
