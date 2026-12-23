package com.kkc.sheettracker.data.mixservice

import com.google.gson.JsonObject
import com.kkc.sheettracker.data.cnc.CncMachine
import java.io.IOException

internal class XilogRepairException(
    message: String,
    val terminal: Boolean,
    /** Nothing was changed, and the same request can be sent again once the machine allows it. */
    val retryable: Boolean = false,
    /** The CNC's own name for the refusal. */
    val code: String? = null,
) : IOException(message)

internal data class XilogRepairProposal(
    val expectedSha256: String,
    val proposalSha256: String,
    val corners: Int,
    val original: XilogTopView,
    val proposed: XilogTopView,
    val canApply: Boolean,
)

internal class XilogRepairClient(
    private val machine: CncMachine,
    job: String,
    material: String,
    private val program: String,
) {
    private val actions = XilogProgramActionClient(machine, job, material, program)

    suspend fun preview(): XilogRepairProposal {
        val root = actions.post("overlap-repair", "preview", JsonObject())
        if (root.text("machineId") != machine.id || !program.equals(root.text("program"), true)) invalidAction()
        val original = decodePreview(root.obj("original"))
        val proposed = decodePreview(root.obj("proposed"))
        val corners = root["corners"]?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asInt
            ?: invalidAction()
        if (corners <= 0 || proposed.partOverlaps.size >= original.partOverlaps.size) invalidAction()
        return XilogRepairProposal(
            root.digest("expectedSha256"), root.digest("proposalSha256"),
            corners, original, proposed, root["canApply"].booleanValue() ?: invalidAction(),
        )
    }

    suspend fun apply(proposal: XilogRepairProposal, requestId: String) {
        val accepted = actions.post("overlap-repair", "apply", JsonObject().apply {
            addProperty("requestId", requestId)
            addProperty("expectedSha256", proposal.expectedSha256)
            addProperty("proposalSha256", proposal.proposalSha256)
        })
        val terminal = actions.await(accepted, "pgm_corner_repair")
        val outcome = terminal.result as? Map<*, *> ?: invalidAction()
        val file = (outcome["files"] as? List<*>)?.singleOrNull() as? Map<*, *> ?: invalidAction()
        if (outcome["requestId"] != requestId || !program.equals(file["name"] as? String, true)) invalidAction()
        if (outcome["ok"] != true || file["status"] != "succeeded") {
            val error = if (file["status"] == "failed_restore_error") {
                "Repair failed. Check the CNC and recovery backup ${file["backup"]}."
            } else (file["error"] as? Map<*, *>)?.get("message") as? String ?: "The CNC did not apply the repair."
            throw XilogRepairException(error, true)
        }
    }
}
