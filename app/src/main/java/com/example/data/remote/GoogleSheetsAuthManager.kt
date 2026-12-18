package com.example.data.remote

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface AuthCheckResult {
  data class Authorized(val accessToken: String) : AuthCheckResult
  data class NeedsConsent(val pendingIntent: PendingIntent) : AuthCheckResult
  data class Failed(val message: String) : AuthCheckResult
}

class GoogleSheetsAuthManager(private val context: Context) {

  private val requestedScopes = listOf(
    Scope("https://www.googleapis.com/auth/spreadsheets"),
    Scope("https://www.googleapis.com/auth/userinfo.email"),
  )

  suspend fun authorize(): AuthCheckResult {
    return try {
      val request = AuthorizationRequest.builder()
        .setRequestedScopes(requestedScopes)
        .build()
      val result: AuthorizationResult =
        Identity.getAuthorizationClient(context).authorize(request).awaitResult()
      val pending = result.pendingIntent
      val token = result.accessToken
      when {
        result.hasResolution() && pending != null -> AuthCheckResult.NeedsConsent(pending)
        !token.isNullOrBlank() -> AuthCheckResult.Authorized(token)
        else -> AuthCheckResult.Failed("Token akses Google Sheets tidak tersedia.")
      }
    } catch (e: ApiException) {
      AuthCheckResult.Failed(mapApiExceptionMessage(e))
    } catch (e: Exception) {
      AuthCheckResult.Failed(e.localizedMessage ?: "Gagal menghubungi layanan Google Play.")
    }
  }

  fun parseConsentResult(intent: Intent?): Result<String> {
    if (intent == null) {
      return Result.failure(IllegalStateException("Otorisasi Google Sheets dibatalkan atau tidak ada respons."))
    }
    return try {
      val result = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(intent)
      val token = result.accessToken
      if (!token.isNullOrBlank()) {
        Result.success(token)
      } else {
        Result.failure(IllegalStateException("Izin Google Sheets dibatalkan atau token kosong."))
      }
    } catch (e: ApiException) {
      Result.failure(IllegalStateException(mapApiExceptionMessage(e), e))
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  private fun mapApiExceptionMessage(e: ApiException): String {
    return when (e.statusCode) {
      10 -> "Konfigurasi OAuth Android belum terdaftar (Error 10: DEVELOPER_ERROR). Pastikan Android OAuth Client ID dengan Package & SHA-1 aplikasi sudah dibuat di Google Cloud Console."
      7 -> "Gagal terhubung ke server Google (Error 7: Jaringan). Periksa koneksi internet Anda."
      16, 12501 -> "Login / izin Google Sheets dibatalkan (Error ${e.statusCode})."
      12500 -> "Gagal masuk ke akun Google (Error 12500). Pastikan email terdaftar sebagai Test User di OAuth Consent Screen dan Google Play Services aktif."
      else -> "Gagal otorisasi Google (Kode ${e.statusCode}): ${e.localizedMessage ?: "Terjadi kesalahan."}"
    }
  }

  private suspend fun <T> Task<T>.awaitResult(): T =
    suspendCancellableCoroutine { cont ->
      addOnSuccessListener { result ->
        if (cont.isActive) cont.resume(result)
      }
      addOnFailureListener { exc ->
        if (cont.isActive) cont.resumeWithException(exc)
      }
      addOnCanceledListener {
        if (cont.isActive) cont.cancel()
      }
    }
}
