package com.lrds.finner.core.sync

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.lrds.finner.core.model.AuthFailureReason
import com.lrds.finner.core.model.GoogleIdTokenPayload
import com.lrds.finner.core.model.HouseholdAuthException
import kotlinx.coroutines.CancellationException

/**
 * Android Credential Manager helper encapsulating Google ID token acquisition at the UI boundary.
 */
object GoogleIdTokenFetcher {
    @Suppress("TooGenericExceptionCaught")
    suspend fun fetch(
        activityContext: Context,
        webClientId: String,
    ): Result<GoogleIdTokenPayload> = try {
        val credentialManager = CredentialManager.create(activityContext)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val credentialResponse = credentialManager.getCredential(
            request = request,
            context = activityContext,
        )

        val credential = credentialResponse.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            Result.success(
                GoogleIdTokenPayload(
                    idToken = googleIdTokenCredential.idToken,
                    displayName = googleIdTokenCredential.displayName,
                ),
            )
        } else {
            Result.failure(HouseholdAuthException(AuthFailureReason.INVALID_GOOGLE_CREDENTIAL))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
