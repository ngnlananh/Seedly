package com.seedly.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seedly.app.domain.model.AuthState
import com.seedly.app.domain.usecase.ContinueAsGuestUseCase
import com.seedly.app.domain.usecase.ObserveAuthStateUseCase
import com.seedly.app.domain.usecase.SendPasswordResetEmailUseCase
import com.seedly.app.domain.usecase.SignInWithEmailUseCase
import com.seedly.app.domain.usecase.SignInWithGoogleUseCase
import com.seedly.app.domain.usecase.SignOutUseCase
import com.seedly.app.domain.usecase.SignUpWithEmailUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    observeAuthStateUseCase: ObserveAuthStateUseCase,
    private val signInWithEmailUseCase: SignInWithEmailUseCase,
    private val signInWithGoogleUseCase: SignInWithGoogleUseCase,
    private val signUpWithEmailUseCase: SignUpWithEmailUseCase,
    private val continueAsGuestUseCase: ContinueAsGuestUseCase,
    private val signOutUseCase: SignOutUseCase,
    private val sendPasswordResetEmailUseCase: SendPasswordResetEmailUseCase
) : ViewModel() {

    val authState: StateFlow<AuthState> = observeAuthStateUseCase()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AuthState.Loading
        )

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _shouldRequestNotificationPermission = MutableStateFlow(false)
    val shouldRequestNotificationPermission: StateFlow<Boolean> =
        _shouldRequestNotificationPermission.asStateFlow()

    fun consumeNotificationPermissionRequest() {
        _shouldRequestNotificationPermission.value = false
    }

    fun onModeChange(isLoginMode: Boolean) {
        _uiState.update {
            it.copy(
                isLoginMode = isLoginMode,
                errorMessage = null,
                infoMessage = null
            )
        }
    }

    fun onDisplayNameChange(value: String) {
        _uiState.update { it.copy(displayName = value, errorMessage = null) }
    }

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value, errorMessage = null, infoMessage = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun onConfirmPasswordChange(value: String) {
        _uiState.update { it.copy(confirmPassword = value, errorMessage = null) }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun onToggleConfirmPasswordVisibility() {
        _uiState.update { it.copy(isConfirmPasswordVisible = !it.isConfirmPasswordVisible) }
    }

    fun onSubmit() {
        val current = _uiState.value
        if (current.isLoading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }

            val result = if (current.isLoginMode) {
                signInWithEmailUseCase(
                    email = current.email,
                    password = current.password
                )
            } else {
                signUpWithEmailUseCase(
                    email = current.email,
                    password = current.password,
                    confirmPassword = current.confirmPassword,
                    displayName = current.displayName
                )
            }

            result
                .onSuccess {
                    if (!current.isLoginMode) {
                        _shouldRequestNotificationPermission.value = true
                    }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            password = "",
                            confirmPassword = "",
                            errorMessage = null
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Đã xảy ra lỗi."
                        )
                    }
                }
        }
    }

    fun onSignInWithGoogleStart() {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
    }

    fun onGoogleSignInOutcome(outcome: GoogleSignInOutcome) {
        when (outcome) {
            GoogleSignInOutcome.Cancelled,
            GoogleSignInOutcome.FallbackRequired -> {
                _uiState.update { it.copy(isLoading = false) }
            }
            is GoogleSignInOutcome.Failure -> {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = outcome.message
                    )
                }
            }
            is GoogleSignInOutcome.Success -> {
                viewModelScope.launch {
                    _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
                    signInWithGoogleUseCase(outcome.idToken)
                        .onSuccess {
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    password = "",
                                    confirmPassword = "",
                                    errorMessage = null
                                )
                            }
                        }
                        .onFailure { error ->
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    errorMessage = error.message ?: "Đăng nhập Google thất bại."
                                )
                            }
                        }
                }
            }
        }
    }

    fun onContinueAsGuest() {
        if (_uiState.value.isLoading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            continueAsGuestUseCase()
                .onSuccess {
                    _shouldRequestNotificationPermission.value = true
                    _uiState.update { it.copy(isLoading = false) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Không thể vào chế độ khách."
                        )
                    }
                }
        }
    }

    fun onForgotPassword() {
        val current = _uiState.value
        if (current.isLoading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            sendPasswordResetEmailUseCase(current.email)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            infoMessage = "Đã gửi email đặt lại mật khẩu tới ${current.email.trim()}."
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Không thể gửi email đặt lại mật khẩu."
                        )
                    }
                }
        }
    }

    fun onSignOut() {
        viewModelScope.launch {
            signOutUseCase()
        }
    }
}
