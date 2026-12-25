@file:Suppress("DEPRECATION")

package com.seedly.app.ui.auth

import android.content.Context
import android.content.Intent
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes
import com.google.android.gms.common.api.ApiException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.CancellationException

sealed interface GoogleSignInOutcome {
    data class Success(val idToken: String) : GoogleSignInOutcome
    data object Cancelled : GoogleSignInOutcome
    data object FallbackRequired : GoogleSignInOutcome
    data class Failure(val message: String) : GoogleSignInOutcome
}

object GoogleSignInHelper {

    suspend fun requestGoogleIdToken(context: Context): GoogleSignInOutcome {
        val webClientId = resolveWebClientId(context)
        if (webClientId.isNullOrBlank()) {
            return GoogleSignInOutcome.Failure(
                "Chưa cấu hình Google Sign-In (thiếu default_web_client_id trong google-services.json)."
            )
        }

        val credentialManager = CredentialManager.create(context)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val result = credentialManager.getCredential(
                context = context,
                request = request
            )
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
                GoogleSignInOutcome.Success(googleCredential.idToken)
            } else {
                GoogleSignInOutcome.FallbackRequired
            }
        } catch (_: GetCredentialCancellationException) {
            GoogleSignInOutcome.Cancelled
        } catch (_: GetCredentialProviderConfigurationException) {
            GoogleSignInOutcome.FallbackRequired
        } catch (_: NoCredentialException) {
            GoogleSignInOutcome.FallbackRequired
        } catch (e: GoogleIdTokenParsingException) {
            GoogleSignInOutcome.Failure(e.localizedMessage ?: "Token Google không hợp lệ.")
        } catch (e: GetCredentialException) {
            if (e.message?.contains("no provider", ignoreCase = true) == true) {
                GoogleSignInOutcome.FallbackRequired
            } else {
                GoogleSignInOutcome.Failure(e.localizedMessage ?: "Đăng nhập Google thất bại.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            GoogleSignInOutcome.Failure(e.localizedMessage ?: "Đăng nhập Google thất bại.")
        }
    }

    fun createLegacySignInIntent(context: Context): Intent? {
        val webClientId = resolveWebClientId(context) ?: return null
        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(webClientId)
            .requestEmail()
            .build()
        return GoogleSignIn.getClient(context, options).signInIntent
    }

    fun parseLegacySignInResult(data: Intent?): GoogleSignInOutcome {
        return try {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            val account = task.getResult(ApiException::class.java)
            val idToken = account.idToken
            if (idToken.isNullOrBlank()) {
                GoogleSignInOutcome.Failure("Không lấy được Google ID Token.")
            } else {
                GoogleSignInOutcome.Success(idToken)
            }
        } catch (e: ApiException) {
            if (e.statusCode == GoogleSignInStatusCodes.SIGN_IN_CANCELLED) {
                GoogleSignInOutcome.Cancelled
            } else {
                GoogleSignInOutcome.Failure(
                    "Đăng nhập Google thất bại (mã lỗi ${e.statusCode})."
                )
            }
        } catch (e: Exception) {
            GoogleSignInOutcome.Failure(e.localizedMessage ?: "Đăng nhập Google thất bại.")
        }
    }

    private fun resolveWebClientId(context: Context): String? {
        val resId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        if (resId == 0) return null
        return context.getString(resId).trim().takeIf { it.isNotEmpty() }
    }
}
