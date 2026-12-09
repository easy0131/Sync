package com.example.myapplication.data.remote

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Test

class GoogleCredentialClientTest {
    @Test fun successfulTokenIsReturnedForServerVerification() = runBlocking {
        assertEquals(GoogleSignInResult.Success("test-token"), fetchGoogleSignInResult { "test-token" })
    }

    @Test fun accountNotAvailableHasActionableMessageWithoutProviderDetails() = runBlocking {
        val result = fetchGoogleSignInResult { throw NoCredentialException("private provider detail") }
        assertEquals(GoogleSignInResult.Failure(GoogleSignInFailure.NO_CREDENTIAL), result)
    }

    @Test fun dismissingAccountPickerIsNotAnError() = runBlocking {
        assertEquals(GoogleSignInResult.Cancelled, fetchGoogleSignInResult { throw GetCredentialCancellationException() })
    }

    @Test fun interruptedRequestCanBeRetried() = runBlocking {
        assertEquals(
            GoogleSignInResult.Failure(GoogleSignInFailure.INTERRUPTED),
            fetchGoogleSignInResult { throw GetCredentialInterruptedException() },
        )
    }

    @Test fun missingOrUnsupportedProviderOffersEmailLogin() = runBlocking {
        for (failure in listOf(GetCredentialProviderConfigurationException(), GetCredentialUnsupportedException())) {
            assertEquals(GoogleSignInResult.Failure(GoogleSignInFailure.UNAVAILABLE), fetchGoogleSignInResult { throw failure })
        }
    }

    @Test fun malformedOrEmptyTokenCannotBeSubmitted() = runBlocking {
        assertEquals(GoogleSignInResult.Failure(GoogleSignInFailure.INVALID_RESPONSE), fetchGoogleSignInResult { "  " })
        assertEquals(
            GoogleSignInResult.Failure(GoogleSignInFailure.INVALID_RESPONSE),
            fetchGoogleSignInResult { throw IllegalArgumentException("wrong credential type") },
        )
    }

    @Test fun temporaryErrorDoesNotExposeRawMessage() = runBlocking {
        assertEquals(GoogleSignInResult.Failure(GoogleSignInFailure.RETRY), fetchGoogleSignInResult { throw IOException("sensitive detail") })
    }

    @Test fun lifecycleCancellationIsRethrown() = runBlocking {
        val cancellation = CancellationException("screen disposed")
        try {
            fetchGoogleSignInResult { throw cancellation }
            fail("Cancellation must propagate")
        } catch (actual: CancellationException) {
            assertSame(cancellation, actual)
        }
    }

    @Test fun lateProviderSuccessAfterScreenClosesIsDiscarded() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var delivered: GoogleSignInResult? = null
        val job = launch {
            delivered = fetchGoogleSignInResult {
                withContext(NonCancellable) {
                    started.complete(Unit)
                    release.await()
                    "late-token"
                }
            }
        }
        started.await()
        job.cancel()
        release.complete(Unit)
        job.join()
        assertNull(delivered)
    }
}
