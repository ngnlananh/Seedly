package com.seedly.app.domain.model

/**
 * Represents the current authentication/session state of the application.
 */
sealed interface AuthState {
    data object Loading : AuthState
    data object Unauthenticated : AuthState
    data class Authenticated(val user: AuthUser) : AuthState
    data object Guest : AuthState
}
