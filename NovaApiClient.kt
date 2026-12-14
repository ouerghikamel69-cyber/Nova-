package com.nova.superapp.data.network

import com.google.firebase.auth.FirebaseAuth
import com.nova.superapp.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class NovaChatTurn(val role: String, val text: String)

@Singleton
class NovaApiClient @Inject constructor(
    private val firebaseAuth: FirebaseAuth
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .callTimeout(100, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun askAiAssistant(
        prompt: String,
        mode: String = "general",
        history: List<NovaChatTurn> = emptyList()
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val signedInUser = firebaseAuth.currentUser
                ?: throw IllegalStateException("Please sign in again to use NOVA AI.")
            val cachedToken = signedInUser.getIdToken(false).await().token
            val idToken = cachedToken?.takeIf { it.isNotBlank() }
                ?: signedInUser.getIdToken(true).await().token?.takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("Firebase could not create a sign-in token. Please sign in again.")

            val historyJson = JSONArray()
            history.takeLast(8).forEach { turn ->
                historyJson.put(JSONObject().put("role", turn.role).put("text", turn.text))
            }
            val payload = JSONObject()
                .put("prompt", prompt)
                .put("mode", mode)
                .put("history", historyJson)
                .toString()

            val request = Request.Builder()
                .url("${BuildConfig.NOVA_API_BASE_URL}/api/ai/chat")
                // Send the standard bearer header plus a dedicated fallback header.
                // Both carry the same short-lived Firebase ID token over HTTPS.
                .header("Authorization", "Bearer $idToken")
                .header("X-Firebase-ID-Token", idToken)
                .header("Accept", "application/json")
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val bodyString = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val message = runCatching { JSONObject(bodyString).optString("error") }
                        .getOrDefault("")
                    throw IllegalStateException(
                        message.ifBlank { "NOVA server error (${response.code}). Please try again." }
                    )
                }
                JSONObject(bodyString).getString("reply")
            }
        }
    }
}
