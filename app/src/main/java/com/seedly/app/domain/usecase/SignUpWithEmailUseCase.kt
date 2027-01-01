package com.seedly.app.domain.usecase

import com.seedly.app.domain.model.AuthUser
import com.seedly.app.domain.repository.AuthRepository
import javax.inject.Inject

class SignUpWithEmailUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(
        email: String,
        password: String,
        confirmPassword: String,
        displayName: String? = null
    ): Result<AuthUser> {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isBlank()) {
            return Result.failure(IllegalArgumentException("Vui lòng nhập email."))
        }
        if (!AuthValidation.isValidEmail(trimmedEmail)) {
            return Result.failure(IllegalArgumentException("Email không đúng định dạng."))
        }
        if (password.length < AuthValidation.MIN_PASSWORD_LENGTH) {
            return Result.failure(
                IllegalArgumentException("Mật khẩu phải có ít nhất ${AuthValidation.MIN_PASSWORD_LENGTH} ký tự.")
            )
        }
        if (password != confirmPassword) {
            return Result.failure(IllegalArgumentException("Mật khẩu xác nhận không khớp."))
        }
        val cleanName = displayName?.trim()?.takeIf { it.isNotEmpty() }
        return authRepository.signUpWithEmail(trimmedEmail, password, cleanName)
    }
}
