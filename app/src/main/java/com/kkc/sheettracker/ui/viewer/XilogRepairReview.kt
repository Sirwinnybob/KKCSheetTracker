package com.kkc.sheettracker.ui.viewer

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.data.mixservice.XilogRepairClient
import com.kkc.sheettracker.data.mixservice.XilogRepairException
import com.kkc.sheettracker.data.mixservice.XilogRepairProposal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.UUID

internal class XilogRepairReview(private val client: XilogRepairClient, private val scope: CoroutineScope) {
    var proposal by mutableStateOf<XilogRepairProposal?>(null)
        private set
    var proposed by mutableStateOf(false)
    var status by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    private var requestId = ""

    val view get() = proposal?.let { if (proposed) it.proposed else it.original }

    fun preview() = run("Checking corners…") {
        proposal = client.preview()
        requestId = UUID.randomUUID().toString()
        proposed = false
        status = null
    }

    fun apply(onApplied: () -> Unit) {
        val current = proposal ?: return
        if (!proposed || !current.canApply) return
        run("Applying repair…", applying = true) {
            client.apply(current, requestId)
            proposal = null
            status = "Corner repair applied."
            onApplied()
        }
    }

    fun close() {
        proposal = null
        status = null
    }

    private fun run(message: String, applying: Boolean = false, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        status = message
        scope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                val terminal = (failure as? XilogRepairException)?.terminal == true
                status = if (applying && !terminal) {
                    "Apply could not be confirmed. Retry Apply to check the same request."
                } else {
                    if (applying) proposal = null
                    failure.message ?: "The CNC could not check this repair."
                }
            } finally {
                busy = false
            }
        }
    }
}

@Composable
internal fun XilogRepairControls(review: XilogRepairReview, canPreview: Boolean, onApplied: () -> Unit) {
    val proposal = review.proposal
    if (!canPreview && proposal == null && review.status == null) return
    Surface(shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
            if (proposal != null) {
                Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = !review.proposed, enabled = !review.busy, onClick = { review.proposed = false },
                        label = { Text("Original") })
                    FilterChip(selected = review.proposed, enabled = !review.busy, onClick = { review.proposed = true },
                        label = { Text("Proposed") })
                    TextButton(enabled = !review.busy && review.proposed && proposal.canApply,
                        onClick = { review.apply(onApplied) }) { Text("Apply repair") }
                    TextButton(enabled = !review.busy, onClick = review::close) { Text("Close review") }
                }
                val corners = if (proposal.corners == 1) "1 corner in proposal" else "${proposal.corners} corners in proposal"
                Text(if (proposal.canApply) corners else "$corners · Apply unavailable on this CNC",
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 6.dp, bottom = 4.dp))
            } else if (canPreview) {
                TextButton(enabled = !review.busy, onClick = review::preview) { Text("Preview corner repair") }
            }
            review.status?.let { Text(it, Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall) }
        }
    }
}
