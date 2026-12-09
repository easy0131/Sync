package com.example.myapplication.data.remote

import android.content.Context
import android.content.MutableContextWrapper
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.myapplication.BuildConfig
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

class GoogleCredentialClient(context: Context) {
    private val credentialManager = CredentialManager.create(context.applicationContext)

    suspend fun signIn(activityContext: Context): GoogleSignInResult {
        if (!isConfigured) return GoogleSignInResult.Failure(GoogleSignInFailure.NOT_CONFIGURED)
        return fetchGoogleSignInResult {
            val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
            val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
            val credential = credentialManager.getCredential(
                MutableContextWrapper(activityContext), request
            ).credential
            require(
                credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) { "Unexpected credential type" }
            GoogleIdTokenCredential.createFrom(credential.data).idToken
        }
    }

    companion object {
        val isConfigured: Boolean
            get() = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()
    }
}

sealed interface GoogleSignInResult {
    data class Success(val idToken: String) : GoogleSignInResult
    data object Cancelled : GoogleSignInResult
    data class Failure(val reason: GoogleSignInFailure) : GoogleSignInResult
}

enum class GoogleSignInFailure(val message: String) {
    NOT_CONFIGURED("Google 로그인을 사용할 수 없습니다. 이메일로 로그인해 주세요."),
    NO_CREDENTIAL("사용할 수 있는 Google 계정을 찾지 못했어요. 기기 설정에서 Google 계정의 로그인 상태를 확인하거나 이메일로 로그인해 주세요."),
    INTERRUPTED("Google 로그인이 중단됐어요. 다시 눌러 주세요."),
    UNAVAILABLE("이 기기에서 Google 로그인을 사용할 수 없어요. Google Play 서비스를 확인하거나 이메일로 로그인해 주세요."),
    INVALID_RESPONSE("Google 로그인 정보를 확인하지 못했어요. 다시 시도하거나 이메일로 로그인해 주세요."),
    RETRY("Google 계정을 불러오지 못했어요. 연결 상태를 확인하고 다시 시도해 주세요."),
}

/** Never convert lifecycle cancellation into a login failure or deliver a late token. */
internal suspend fun fetchGoogleSignInResult(requestToken: suspend () -> String): GoogleSignInResult {
    val result = try {
        currentCoroutineContext().ensureActive()
        val token = requestToken()
        currentCoroutineContext().ensureActive()
        if (token.isBlank()) GoogleSignInResult.Failure(GoogleSignInFailure.INVALID_RESPONSE)
        else GoogleSignInResult.Success(token)
    } catch (error: CancellationException) {
        throw error
    } catch (_: GetCredentialCancellationException) {
        GoogleSignInResult.Cancelled
    } catch (_: NoCredentialException) {
        GoogleSignInResult.Failure(GoogleSignInFailure.NO_CREDENTIAL)
    } catch (_: GetCredentialInterruptedException) {
        GoogleSignInResult.Failure(GoogleSignInFailure.INTERRUPTED)
    } catch (_: GetCredentialProviderConfigurationException) {
        GoogleSignInResult.Failure(GoogleSignInFailure.UNAVAILABLE)
    } catch (_: GetCredentialUnsupportedException) {
        GoogleSignInResult.Failure(GoogleSignInFailure.UNAVAILABLE)
    } catch (_: GoogleIdTokenParsingException) {
        GoogleSignInResult.Failure(GoogleSignInFailure.INVALID_RESPONSE)
    } catch (_: IllegalArgumentException) {
        GoogleSignInResult.Failure(GoogleSignInFailure.INVALID_RESPONSE)
    } catch (_: Exception) {
        GoogleSignInResult.Failure(GoogleSignInFailure.RETRY)
    }
    currentCoroutineContext().ensureActive()
    return result
}
