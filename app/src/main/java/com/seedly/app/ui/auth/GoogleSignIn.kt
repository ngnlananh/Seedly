package com.seedly.app.ui.auth

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.seedly.app.R
import kotlin.coroutines.cancellation.CancellationException

/** Trả về Google ID Token, hoặc null nếu người dùng tự đóng hộp thoại. */
suspend fun requestGoogleIdToken(activity: Activity): String? {
    val option = GetSignInWithGoogleOption
        .Builder(activity.getString(R.string.default_web_client_id))
        .build()
    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()

    return try {
        val credential = CredentialManager.create(activity)
            .getCredential(activity, request)
            .credential
        check(
            credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) { "Loại tài khoản không được hỗ trợ." }
        GoogleIdTokenCredential.createFrom(credential.data).idToken
    } catch (e: GetCredentialCancellationException) {
        null
    } catch (e: CancellationException) {
        throw e
    }
}
