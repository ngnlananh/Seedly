package com.seedly.app.domain.usecase

import com.seedly.app.domain.model.AuthUser
import com.seedly.app.domain.repository.AuthRepository
import javax.inject.Inject

class SignInWithEmailUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(email: String, password: String): Result<AuthUser> {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isBlank()) {
            return Result.failure(IllegalArgumentException("Vui lòng nhập email."))
        }
        if (!AuthValidation.isValidEmail(trimmedEmail)) {
            return Result.failure(IllegalArgumentException("Email không đúng định dạng."))
        }
        if (password.isBlank()) {
            return Result.failure(IllegalArgumentException("Vui lòng nhập mật khẩu."))
        }
        return authRepository.signInWithEmail(trimmedEmail, password)
    }
}
