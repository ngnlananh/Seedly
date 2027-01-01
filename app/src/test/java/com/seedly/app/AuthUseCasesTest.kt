package com.seedly.app

import com.seedly.app.domain.model.AuthState
import com.seedly.app.domain.model.AuthUser
import com.seedly.app.domain.repository.AuthRepository
import com.seedly.app.domain.usecase.ContinueAsGuestUseCase
import com.seedly.app.domain.usecase.SignInWithEmailUseCase
import com.seedly.app.domain.usecase.SignInWithGoogleUseCase
import com.seedly.app.domain.usecase.SignOutUseCase
import com.seedly.app.domain.usecase.SignUpWithEmailUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthUseCasesTest {

    private class FakeAuthRepository : AuthRepository {
        private val state = MutableStateFlow<AuthState>(AuthState.Unauthenticated)
        override val authState: Flow<AuthState> = state
        override val currentUser: AuthUser?
            get() = (state.value as? AuthState.Authenticated)?.user

        override suspend fun signInWithEmail(email: String, password: String): Result<AuthUser> {
            val user = AuthUser(uid = "uid-1", email = email, displayName = "Test", isGuest = false)
            state.value = AuthState.Authenticated(user)
            return Result.success(user)
        }

        override suspend fun signInWithGoogle(idToken: String): Result<AuthUser> {
            val user = AuthUser(uid = "uid-google", email = "google@seedly.app", displayName = "Google User", isGuest = false)
            state.value = AuthState.Authenticated(user)
            return Result.success(user)
        }

        override suspend fun signUpWithEmail(
            email: String,
            password: String,
            displayName: String?
        ): Result<AuthUser> {
            val user = AuthUser(uid = "uid-2", email = email, displayName = displayName, isGuest = false)
            state.value = AuthState.Authenticated(user)
            return Result.success(user)
        }

        override suspend fun continueAsGuest(): Result<Unit> {
            state.value = AuthState.Guest
            return Result.success(Unit)
        }

        override suspend fun signOut(): Result<Unit> {
            state.value = AuthState.Unauthenticated
            return Result.success(Unit)
        }

        override suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
            return Result.success(Unit)
        }
    }

    @Test
    fun signInWithInvalidEmailFailsBeforeCallingRepo() = runBlocking {
        val repo = FakeAuthRepository()
        val useCase = SignInWithEmailUseCase(repo)

        val result = useCase("invalid-email", "123456")

        assertTrue(result.isFailure)
        assertEquals(AuthState.Unauthenticated, repo.authState.first())
    }

    @Test
    fun signUpWithMismatchedPasswordFails() = runBlocking {
        val repo = FakeAuthRepository()
        val useCase = SignUpWithEmailUseCase(repo)

        val result = useCase("user@seedly.app", "123456", "654321", "Lan")

        assertTrue(result.isFailure)
        assertEquals(AuthState.Unauthenticated, repo.authState.first())
    }

    @Test
    fun signUpGuestAndSignOutFlowUpdatesAuthState() = runBlocking {
        val repo = FakeAuthRepository()
        val signUp = SignUpWithEmailUseCase(repo)
        val signOut = SignOutUseCase(repo)
        val continueAsGuest = ContinueAsGuestUseCase(repo)

        val signUpResult = signUp("user@seedly.app", "123456", "123456", "Lan")
        assertTrue(signUpResult.isSuccess)
        assertTrue(repo.authState.first() is AuthState.Authenticated)

        signOut()
        assertEquals(AuthState.Unauthenticated, repo.authState.first())

        continueAsGuest()
        assertEquals(AuthState.Guest, repo.authState.first())

        signOut()
        assertEquals(AuthState.Unauthenticated, repo.authState.first())
    }

    @Test
    fun signInWithGoogleValidatesTokenAndAuthenticates() = runBlocking {
        val repo = FakeAuthRepository()
        val signInWithGoogle = SignInWithGoogleUseCase(repo)

        val emptyResult = signInWithGoogle("   ")
        assertTrue(emptyResult.isFailure)
        assertEquals(AuthState.Unauthenticated, repo.authState.first())

        val okResult = signInWithGoogle("valid-id-token")
        assertTrue(okResult.isSuccess)
        assertTrue(repo.authState.first() is AuthState.Authenticated)
    }
}
