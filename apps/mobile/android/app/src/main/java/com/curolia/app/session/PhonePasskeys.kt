package com.curolia.app.session

import android.app.Activity
import android.os.Build
import android.util.Log
import androidx.credentials.CreatePublicKeyCredentialRequest
import androidx.credentials.CreatePublicKeyCredentialResponse
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPublicKeyCredentialOption
import androidx.credentials.PublicKeyCredential
import androidx.credentials.exceptions.CreateCredentialCancellationException
import androidx.credentials.exceptions.CreateCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.credentials.exceptions.domerrors.InvalidStateError
import androidx.credentials.exceptions.publickeycredential.CreatePublicKeyCredentialDomException
import kotlinx.coroutines.runBlocking

/**
 * Passkeys through Android's Credential Manager, which shows the window of the phone's password
 * manager. Android only lets the app use the site's passkeys when the site names the app in
 * `/.well-known/assetlinks.json`, so this does not work in a build that is signed with another key.
 */
class PhonePasskeys(private val activity: Activity) : PasskeyPrompt {
    private val manager = CredentialManager.create(activity)

    override fun create(options: String): PasskeyAnswer = try {
        val made = runBlocking { manager.createCredential(activity, CreatePublicKeyCredentialRequest(options)) }
        PasskeyAnswer.Given((made as CreatePublicKeyCredentialResponse).registrationResponseJson)
    } catch (error: CreateCredentialCancellationException) {
        PasskeyAnswer.Cancelled
    } catch (error: CreateCredentialException) {
        Log.w(TAG, "No passkey made: ${error.type}", error)
        val exists = error is CreatePublicKeyCredentialDomException && error.domError is InvalidStateError
        PasskeyAnswer.Failed(if (exists) "exists" else null)
    }

    override fun use(options: String): PasskeyAnswer = try {
        val request = GetCredentialRequest(listOf(GetPublicKeyCredentialOption(options)))
        val used = runBlocking { manager.getCredential(activity, request) }.credential
        PasskeyAnswer.Given((used as PublicKeyCredential).authenticationResponseJson)
    } catch (error: GetCredentialCancellationException) {
        PasskeyAnswer.Cancelled
    } catch (error: GetCredentialException) {
        Log.w(TAG, "No passkey used: ${error.type}", error)
        PasskeyAnswer.Failed(if (error is NoCredentialException) "none" else null)
    }

    companion object {
        /** Android has passkeys since version 9. */
        val available: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

        private const val TAG = "CuroliaPasskeys"
    }
}
