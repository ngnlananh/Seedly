package com.seedly.app.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.seedly.app.MainScreen
import com.seedly.app.domain.model.AuthState
import com.seedly.app.settings.AppSettings
import com.seedly.app.ui.auth.AuthScreen
import com.seedly.app.ui.auth.AuthViewModel

@Composable
fun SeedlyNavGraph(
    settings: AppSettings,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    openHomeSignal: Int = 0,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    authViewModel: AuthViewModel = hiltViewModel()
) {
    val authState by authViewModel.authState.collectAsStateWithLifecycle()
    val uiState by authViewModel.uiState.collectAsStateWithLifecycle()
    val shouldRequestNotificationPermission by authViewModel.shouldRequestNotificationPermission.collectAsStateWithLifecycle()

    if (authState is AuthState.Loading) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    LaunchedEffect(authState) {
        when (authState) {
            is AuthState.Authenticated,
            AuthState.Guest -> {
                if (navController.currentDestination?.route != Screen.Home.route) {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Auth.route) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
            AuthState.Unauthenticated -> {
                if (navController.currentDestination?.route != Screen.Auth.route) {
                    navController.navigate(Screen.Auth.route) {
                        popUpTo(Screen.Home.route) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
            AuthState.Loading -> Unit
        }
    }

    val startDestination = when (authState) {
        is AuthState.Authenticated, AuthState.Guest -> Screen.Home.route
        AuthState.Unauthenticated, AuthState.Loading -> Screen.Auth.route
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        composable(Screen.Auth.route) {
            AuthScreen(
                uiState = uiState,
                onModeChange = authViewModel::onModeChange,
                onDisplayNameChange = authViewModel::onDisplayNameChange,
                onEmailChange = authViewModel::onEmailChange,
                onPasswordChange = authViewModel::onPasswordChange,
                onConfirmPasswordChange = authViewModel::onConfirmPasswordChange,
                onTogglePasswordVisibility = authViewModel::onTogglePasswordVisibility,
                onToggleConfirmPasswordVisibility = authViewModel::onToggleConfirmPasswordVisibility,
                onSubmit = authViewModel::onSubmit,
                onGoogleSignInStart = authViewModel::onSignInWithGoogleStart,
                onGoogleSignInOutcome = authViewModel::onGoogleSignInOutcome,
                onContinueAsGuest = authViewModel::onContinueAsGuest,
                onForgotPassword = authViewModel::onForgotPassword
            )
        }

        composable(Screen.Home.route) {
            MainScreen(
                settings = settings,
                onChange = onSettingsChange,
                authState = authState,
                onSignOut = authViewModel::onSignOut,
                openHomeSignal = openHomeSignal,
                shouldRequestNotificationPermission = shouldRequestNotificationPermission,
                onNotificationPermissionRequested = authViewModel::consumeNotificationPermissionRequest
            )
        }
    }
}
