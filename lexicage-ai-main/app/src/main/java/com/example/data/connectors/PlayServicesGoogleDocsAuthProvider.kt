package com.example.data.connectors

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope

sealed interface GoogleDocsOAuthOutcome {
    data class Authorized(val accessToken: String) : GoogleDocsOAuthOutcome
    data class NeedsResolution(val pendingIntent: PendingIntent) : GoogleDocsOAuthOutcome
    data class Failed(val message: String) : GoogleDocsOAuthOutcome
}

/**
 * Implementação oficial do slot [GoogleDocsAuthProvider] usando Google Play Services
 * `Identity.getAuthorizationClient` (`play-services-auth:22.0.0`) com escopo mínimo
 * `https://www.googleapis.com/auth/drive.file` (ADR-0021).
 */
class PlayServicesGoogleDocsAuthProvider(
    private val context: Context,
    private val cachedTokenProvider: () -> String? = { null }
) : GoogleDocsAuthProvider {

    override suspend fun getAccessToken(): String? =
        cachedTokenProvider()?.trim()?.takeIf { it.isNotBlank() }

    fun buildAuthorizationRequest(
        scopes: List<String> = listOf(GoogleDocsApiClient.GOOGLE_DOCS_SCOPE_DRIVE_FILE)
    ): AuthorizationRequest {
        val gmsScopes = scopes
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map { Scope(it) }
        return AuthorizationRequest.builder()
            .setRequestedScopes(gmsScopes)
            .build()
    }

    fun requestAuthorization(
        scopes: List<String> = listOf(GoogleDocsApiClient.GOOGLE_DOCS_SCOPE_DRIVE_FILE),
        onOutcome: (GoogleDocsOAuthOutcome) -> Unit
    ) {
        val request = buildAuthorizationRequest(scopes)
        runCatching {
            Identity.getAuthorizationClient(context)
                .authorize(request)
                .addOnSuccessListener { result ->
                    if (result.hasResolution()) {
                        val pending = result.pendingIntent
                        if (pending != null) {
                            onOutcome(GoogleDocsOAuthOutcome.NeedsResolution(pending))
                        } else {
                            onOutcome(
                                GoogleDocsOAuthOutcome.Failed(
                                    "O Google solicitou consentimento, mas não retornou PendingIntent."
                                )
                            )
                        }
                    } else {
                        val token = result.accessToken?.trim().orEmpty()
                        if (token.isNotBlank()) {
                            onOutcome(GoogleDocsOAuthOutcome.Authorized(token))
                        } else {
                            onOutcome(
                                GoogleDocsOAuthOutcome.Failed(
                                    "Autorização concluída sem accessToken. Verifique o OAuth Client ID Android (SHA-1) no Google Cloud Console."
                                )
                            )
                        }
                    }
                }
                .addOnFailureListener { err ->
                    onOutcome(
                        GoogleDocsOAuthOutcome.Failed(
                            "Falha na autorização Google: ${err.localizedMessage ?: "verifique Google Play Services e SHA-1 no Cloud Console."}"
                        )
                    )
                }
        }.onFailure { err ->
            onOutcome(
                GoogleDocsOAuthOutcome.Failed(
                    "Google Play Services indisponível neste dispositivo: ${err.localizedMessage ?: "erro interno"}"
                )
            )
        }
    }

    fun parseActivityResult(data: Intent?): GoogleDocsOAuthOutcome {
        if (data == null) {
            return GoogleDocsOAuthOutcome.Failed("Autorização cancelada pelo usuário.")
        }
        return runCatching {
            val result = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            val token = result.accessToken?.trim().orEmpty()
            if (token.isNotBlank()) {
                GoogleDocsOAuthOutcome.Authorized(token)
            } else {
                GoogleDocsOAuthOutcome.Failed("Consentimento concluído sem retorno de accessToken.")
            }
        }.getOrElse { err ->
            GoogleDocsOAuthOutcome.Failed(
                "Erro ao processar retorno OAuth do Google: ${err.localizedMessage ?: "erro desconhecido"}"
            )
        }
    }
}
