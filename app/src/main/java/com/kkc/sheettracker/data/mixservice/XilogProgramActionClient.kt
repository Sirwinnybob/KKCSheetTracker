package com.kkc.sheettracker.data.mixservice

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.kkc.sheettracker.data.cnc.CncMachine
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal class XilogProgramActionClient(
    private val machine: CncMachine,
    private val job: String,
    private val material: String,
    private val program: String,
) {
    suspend fun await(accepted: JsonObject, kind: String): MixServiceOperation {
        val id = accepted.obj("operation").text("id")?.takeIf { it.matches(operationId) } ?: invalidAction()
        val operations = MixServiceClient(machine)
        val terminal = withTimeoutOrNull(240_000) {
            var state = operations.getOperation(id)
            while (state.state == "queued" || state.state == "running") {
                delay(700)
                state = operations.getOperation(id)
            }
            state
        } ?: throw XilogRepairException("The CNC is still checking this program.", false)
        if (terminal.kind != kind || terminal.job != job || terminal.material != material) invalidAction()
        if (terminal.state == "failed") throw XilogRepairException(
            terminal.error ?: "The CNC did not complete this change.",
            terminal.mutation == "refused_before_mutation" || terminal.code == "edit_rollback_failed",
        )
        if (terminal.state != "completed") throw XilogRepairException("The CNC did not confirm this change.", false)
        return terminal
    }

    suspend fun post(workflow: String, action: String, body: JsonObject): JsonObject = withContext(Dispatchers.IO) {
        val url = machine.baseUrl.toHttpUrl().newBuilder().addPathSegment("jobs").addPathSegment(job)
            .addPathSegment("materials").addPathSegment(material).addPathSegment("pgms").addPathSegment(program)
            .addPathSegment(workflow).addPathSegment(action).build()
        body.addProperty("machineId", machine.id)
        val request = Request.Builder().url(url).post(body.toString().toRequestBody(jsonMediaType)).build()
        transport.newCall(request).execute().use { response ->
            val source = response.body?.source() ?: invalidAction()
            if (source.request(maxResponse + 1)) throw XilogRepairException("The program preview is too large.", true)
            val value = runCatching { JsonParser.parseString(source.readUtf8()) }.getOrNull()
                ?.takeIf { it.isJsonObject }?.asJsonObject
            if (!response.isSuccessful) throw XilogRepairException(
                value?.text("error") ?: "This program action is unavailable on ${machine.displayName}.",
                response.code < 500,
                code = value?.text("code"),
            )
            if (value == null || value["ok"].booleanValue() != true) invalidAction()
            value
        }
    }

    private companion object {
        const val maxResponse = 32L * 1024 * 1024
        val jsonMediaType = "application/json".toMediaType()
        val operationId = Regex("[0-9a-f]{32}")
        val transport = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .callTimeout(150, TimeUnit.SECONDS)
            .readTimeout(150, TimeUnit.SECONDS)
            // The CNC may close a pooled connection while the operator reviews. Writes are never replayed.
            .connectionPool(ConnectionPool(0, 1, TimeUnit.SECONDS))
            .followRedirects(false)
            .retryOnConnectionFailure(false)
            .build()

    }
}

internal fun JsonObject.text(key: String): String? =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString
internal fun JsonObject.obj(key: String): JsonObject = get(key)?.takeIf { it.isJsonObject }?.asJsonObject ?: invalidAction()
internal fun JsonObject.digest(key: String): String = text(key)?.takeIf { it.matches(Regex("[0-9a-f]{64}")) } ?: invalidAction()
internal fun JsonElement?.booleanValue(): Boolean? =
    this?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean

internal fun invalidAction(): Nothing = throw XilogRepairException("The CNC returned an invalid program action response.", false)
