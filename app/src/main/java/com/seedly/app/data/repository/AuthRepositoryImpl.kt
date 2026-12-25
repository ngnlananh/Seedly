package com.seedly.app.data.repository

import kotlinx.coroutines.withTimeoutOrNull
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.seedly.app.data.local.AuthPreferencesDataSource
import com.seedly.app.data.remote.FirebaseAuthDataSource
import com.seedly.app.domain.model.AuthState
import com.seedly.app.domain.model.AuthUser
import com.seedly.app.domain.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val firebaseAuthDataSource: FirebaseAuthDataSource,
    private val authPreferencesDataSource: AuthPreferencesDataSource,
    private val syncRepository: FirestoreSyncRepository
) : AuthRepository {

    override val authState: Flow<AuthState> = combine(
        firebaseAuthDataSource.authStateFlow,
        authPreferencesDataSource.isGuestMode
    ) { firebaseUser, isGuest ->
        when {
            firebaseUser != null -> AuthState.Authenticated(firebaseUser.toDomain())
            isGuest -> AuthState.Guest
            else -> AuthState.Unauthenticated
        }
    }

    override val currentUser: AuthUser?
        get() = firebaseAuthDataSource.currentUser?.toDomain()

    override suspend fun signInWithEmail(email: String, password: String): Result<AuthUser> {
        return runAuthCatching {
            val user = firebaseAuthDataSource.signInWithEmail(email, password)
            authPreferencesDataSource.setGuestMode(false)
            user.toDomain()
        }
    }

    override suspend fun signInWithGoogle(idToken: String): Result<AuthUser> {
        return runAuthCatching {
            val user = firebaseAuthDataSource.signInWithGoogle(idToken)
            authPreferencesDataSource.setGuestMode(false)
            user.toDomain()
        }
    }

    override suspend fun signUpWithEmail(
        email: String,
        password: String,
        displayName: String?
    ): Result<AuthUser> {
        return runAuthCatching {
            val user = firebaseAuthDataSource.signUpWithEmail(email, password, displayName)
            authPreferencesDataSource.setGuestMode(false)
            user.toDomain()
        }
    }

    override suspend fun continueAsGuest(): Result<Unit> {
        return runAuthCatching {
            if (firebaseAuthDataSource.currentUser != null) {
                firebaseAuthDataSource.signOut()
            }
            authPreferencesDataSource.setGuestMode(true)
        }
    }

    override suspend fun signOut(): Result<Unit> {
        return runAuthCatching {
            firebaseAuthDataSource.currentUser?.uid?.let { uid ->
                // Mất mạng hoặc sync lỗi
                try {
                    withTimeoutOrNull(10_000) { syncRepository.syncAndClear(uid) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            }
            firebaseAuthDataSource.signOut()
            authPreferencesDataSource.setGuestMode(false)
        }
    }

    override suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        return runAuthCatching {
            firebaseAuthDataSource.sendPasswordResetEmail(email)
        }
    }

    private inline fun <T> runAuthCatching(block: () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(Exception(mapAuthError(e), e))
        }
    }

    private fun mapAuthError(throwable: Throwable): String {
        return when (throwable) {
            is FirebaseNetworkException ->
                "Không có kết nối mạng. Vui lòng kiểm tra lại Internet."
            is FirebaseTooManyRequestsException ->
                "Quá nhiều yêu cầu. Vui lòng thử lại sau ít phút."
            is FirebaseAuthException -> when (throwable.errorCode) {
                "ERROR_INVALID_EMAIL" -> "Email không đúng định dạng."
                "ERROR_WRONG_PASSWORD",
                "ERROR_INVALID_CREDENTIAL",
                "ERROR_USER_NOT_FOUND" -> "Email hoặc mật khẩu không chính xác."
                "ERROR_USER_DISABLED" -> "Tài khoản này đã bị vô hiệu hóa."
                "ERROR_EMAIL_ALREADY_IN_USE" -> "Email này đã được đăng ký."
                "ERROR_WEAK_PASSWORD" -> "Mật khẩu quá yếu. Vui lòng dùng ít nhất 6 ký tự."
                "ERROR_OPERATION_NOT_ALLOWED" -> "Đăng nhập bằng email chưa được bật trên Firebase."
                "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
                    "Email này đã được đăng ký bằng phương thức đăng nhập khác."
                else -> throwable.localizedMessage ?: "Xác thực thất bại (${throwable.errorCode})."
            }
            else -> throwable.localizedMessage ?: "Đã xảy ra lỗi không xác định."
        }
    }

    private fun FirebaseUser.toDomain(): AuthUser = AuthUser(
        uid = uid,
        email = email,
        displayName = displayName,
        isGuest = false
    )
}
