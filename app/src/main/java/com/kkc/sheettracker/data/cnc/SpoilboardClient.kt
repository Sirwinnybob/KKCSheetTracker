package com.kkc.sheettracker.data.cnc

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

internal enum class SpoilboardAction(val scope: String?) {
    FIX(null),
    IGNORE_ONCE("once"),
    IGNORE_FILE("file"),
}

internal sealed interface SpoilboardResponse {
    data object Accepted : SpoilboardResponse
    data object Conflict : SpoilboardResponse
    data class Failed(val message: String) : SpoilboardResponse
}

private val spoilboardHttp = OkHttpClient.Builder()
    .connectTimeout(3, TimeUnit.SECONDS)
    .callTimeout(20, TimeUnit.SECONDS)
    .retryOnConnectionFailure(false)
    .build()

internal class SpoilboardClient(private val baseUrl: String) {
    suspend fun respond(alertId: String, tabletId: String, action: SpoilboardAction): SpoilboardResponse =
        withContext(Dispatchers.IO) {
            val body = JsonObject().apply {
                addProperty("alertId", alertId)
                addProperty("by", "tablet:$tabletId")
                action.scope?.let { addProperty("scope", it) }
            }
            val endpoint = if (action == SpoilboardAction.FIX) "fix" else "ignore"
            val request = Request.Builder().url("${baseUrl.trimEnd('/')}/spoilboard/$endpoint")
                .post(body.toString().toRequestBody("application/json".toMediaType())).build()
            try {
                spoilboardHttp.newCall(request).execute().use { response ->
                    if (response.code == 409) return@use SpoilboardResponse.Conflict
                    val result = runCatching {
                        JsonParser.parseString(response.body?.string().orEmpty()).asJsonObject
                    }.getOrNull()
                    if (response.isSuccessful && result?.get("ok")?.toString() == "true") {
                        SpoilboardResponse.Accepted
                    } else {
                        val error = result?.get("error")?.takeIf {
                            it.isJsonPrimitive && it.asJsonPrimitive.isString
                        }?.asString
                        SpoilboardResponse.Failed(error ?: "The CNC service returned HTTP ${response.code}.")
                    }
                }
            } catch (_: IOException) {
                SpoilboardResponse.Failed("Couldn’t confirm the action with the CNC. Check the connection and try again.")
            }
        }
}
