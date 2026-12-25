package com.seedly.app.domain.usecase

import com.seedly.app.domain.model.AuthUser
import com.seedly.app.domain.repository.AuthRepository
import javax.inject.Inject

class SignInWithGoogleUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(idToken: String): Result<AuthUser> {
        if (idToken.isBlank()) {
            return Result.failure(IllegalArgumentException("Không nhận được mã xác thực Google."))
        }
        return authRepository.signInWithGoogle(idToken)
    }
}
