package com.kkc.sheettracker.data.mixservice

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.util.concurrent.TimeUnit
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal data class XilogRenestFace(
    val program: String,
    val original: XilogTopView,
    val proposed: XilogTopView,
)

internal data class XilogRenestProposal(
    val partNumbers: List<Int>,
    val expectedSha256: String,
    val proposalSha256: String,
    val metadataRevision: String,
    val mode: String,
    val skinPassAdded: Boolean,
    val finish: XilogRenestFace,
    val first: XilogRenestFace?,
)

internal sealed interface XilogRenestTurn {
    data class Proposal(val value: XilogRenestProposal) : XilogRenestTurn
    data class Question(val text: String) : XilogRenestTurn
}

internal const val DEFAULT_RENEST_INSTRUCTION = "Re-nest the marked bad parts."

/** The CNC agent accepts an opening instruction of up to 1600 characters and replies of up to 800. */
internal const val MAX_RENEST_INSTRUCTION = 1600
internal const val MAX_RENEST_REPLY = 800

/** Question/answer pairs the CNC agent accepts in one conversation. */
internal const val MAX_RENEST_REPLIES = 4

internal class XilogRenestClient(
    private val serverUrl: String,
    private val machineId: String,
    private val job: String,
    private val trackingFile: String,
    private val page: Int,
    private val program: String,
    private val unit: String,
    private val counterpart: String? = null,
) {
    suspend fun preview(parts: List<Int>, revision: String, replies: List<List<String>> = emptyList(),
                        onProgress: (List<String>) -> Unit = {},
                        instruction: String = DEFAULT_RENEST_INSTRUCTION): XilogRenestTurn = coroutineScope {
        val session = UUID.randomUUID().toString().replace("-", "")
        val poll = launch {
            while (true) {
                delay(750)
                try {
                    val result = post("progress", JsonObject().apply { addProperty("sessionId", session) })
                    val steps = result.progressSteps()
                    if (steps.isNotEmpty()) onProgress(steps)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // A failed progress read does not change the preview result.
                }
            }
        }
        try {
            val root = post("preview", draftRequest(parts, revision).apply {
                addProperty("instruction", instruction.trim().ifBlank { DEFAULT_RENEST_INSTRUCTION }.take(MAX_RENEST_INSTRUCTION))
                addProperty("sessionId", session)
                add("replies", gson.toJsonTree(replies))
            })
            onProgress(root.progressSteps())
            decodeTurn(root, parts, revision)
        } finally {
            poll.cancel()
        }
    }

    private fun decodeTurn(root: JsonObject, parts: List<Int>, revision: String): XilogRenestTurn {
        if (root.text("machineId") != machineId || !program.equals(root.text("program"), true) ||
            root.text("expectedSha256") != revision) invalidAction()
        val metadata = root.digest("metadataRevision")
        root.text("question")?.let {
            if (it.isBlank() || it.length > 800) invalidAction()
            return XilogRenestTurn.Question(it)
        }
        val mode = root.text("mode")
        if (mode !in listOf("pack", "in_place") || root["parts"]?.asInt != parts.size) invalidAction()
        val first = root["firstFace"]?.takeIf { it.isJsonObject }?.asJsonObject?.let {
            face(it, it.text("program") ?: invalidAction())
        }
        val finish = face(root, root.text("finishProgram") ?: program)
        if (counterpart != null) {
            if (first == null || setOf(finish.program.lowercase(), first.program.lowercase()) !=
                setOf(program.lowercase(), counterpart.lowercase())) invalidAction()
        } else if (first != null) invalidAction()
        return XilogRenestTurn.Proposal(XilogRenestProposal(parts, revision, root.digest("proposalSha256"), metadata,
            requireNotNull(mode), root["skinPassAdded"].booleanValue() ?: invalidAction(), finish, first))
    }

    suspend fun apply(proposal: XilogRenestProposal, requestId: String): String {
        val result = post("apply", draftRequest(proposal.partNumbers, proposal.expectedSha256).apply {
            addProperty("mode", proposal.mode)
            addProperty("requestId", requestId)
            addProperty("proposalSha256", proposal.proposalSha256)
            addProperty("metadataRevision", proposal.metadataRevision)
        })
        val material = result.text("material") ?: invalidAction()
        val finish = result.text("program") ?: invalidAction()
        if (proposal.first == null) return "$material · $finish"
        val programs = result["programs"]?.takeIf { it.isJsonArray }?.asJsonArray?.map { it.asString }
        if (programs?.size != 2 || programs.last() != finish ||
            !finish.endsWith("Z.pgm") || programs.first() != finish.removeSuffix("Z.pgm") + "A.pgm") invalidAction()
        return "$material · ${programs.joinToString(" / ")}"
    }

    private fun face(root: JsonObject, program: String) =
        XilogRenestFace(program, decodePreview(root.obj("original")), decodePreview(root.obj("proposed")))

    private fun JsonObject.progressSteps() = this["steps"]?.takeIf { it.isJsonArray }?.asJsonArray
        ?.mapNotNull { it.takeIf { step -> step.isJsonPrimitive && step.asJsonPrimitive.isString }?.asString }
        .orEmpty().take(8)

    private fun draftRequest(parts: List<Int>, revision: String) = JsonObject().apply {
        add("partNumbers", gson.toJsonTree(parts))
        addProperty("expectedSha256", revision)
        addProperty("unit", unit)
    }

    private suspend fun post(action: String, body: JsonObject): JsonObject = withContext(Dispatchers.IO) {
        val url = serverUrl.toHttpUrl().newBuilder().addPathSegments("api/cnc/jobs").addPathSegment(job)
            .addPathSegment("sheets").addPathSegment(trackingFile).addPathSegment(page.toString())
            .addPathSegment("renest").addPathSegment(action)
            .addQueryParameter("machine", machineId).addQueryParameter("program", program).build()
        val request = Request.Builder().url(url).post(body.toString().toRequestBody(json)).build()
        (if (action == "progress") progressTransport else transport).newCall(request).execute().use { response ->
            val source = response.body?.source() ?: invalidAction()
            if (source.request(32L * 1024 * 1024 + 1)) invalidAction()
            val result = runCatching { JsonParser.parseString(source.readUtf8()).asJsonObject }.getOrNull()
            if (!response.isSuccessful) throw XilogRepairException(
                result?.text("error") ?: result?.text("detail") ?: "The remake service is unavailable.",
                response.code < 500,
            )
            if (result == null || result["ok"].booleanValue() != true) invalidAction()
            result
        }
    }

    private companion object {
        val gson = Gson()
        val json = "application/json".toMediaType()
        val transport = OkHttpClient.Builder().connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(105, TimeUnit.SECONDS).callTimeout(110, TimeUnit.SECONDS)
            .followRedirects(false).retryOnConnectionFailure(false).build()
        val progressTransport = transport.newBuilder().callTimeout(3, TimeUnit.SECONDS).build()
    }
}
