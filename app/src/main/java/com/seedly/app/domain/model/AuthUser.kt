package com.seedly.app.domain.model

/**
 * Represents an authenticated user or guest session in the domain layer.
 */
data class AuthUser(
    val uid: String,
    val email: String?,
    val displayName: String?,
    val isGuest: Boolean
)
