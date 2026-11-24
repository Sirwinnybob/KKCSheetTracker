package com.kkc.sheettracker.data

import com.google.gson.JsonParser
import com.kkc.sheettracker.data.models.JobLabel
import java.io.File

internal data class JobBoardEntry(
    val labels: List<JobLabel>,
    val isPending: Boolean,
    val boardSection: Int,
    val isDeleted: Boolean
)

internal data class JobBoardSnapshot(
    val labels: List<JobLabel> = emptyList(),
    val jobs: Map<String, JobBoardEntry> = emptyMap()
) {
    companion object {
        fun read(baseDir: File): JobBoardSnapshot? {
            val file = File(baseDir, "job_board.json")
            return try {
                val root = JsonParser.parseString(file.readText()).asJsonObject
                val labels = buildMap {
                    root.getAsJsonArray("labels")?.forEach { element ->
                        val label = element.asJsonObject
                        val id = label.get("id")?.asInt ?: return@forEach
                        val name = label.get("name")?.asString ?: return@forEach
                        put(id, JobLabel(id, name, label.get("color")?.asString ?: "#888888"))
                    }
                }
                val jobs = buildMap {
                    root.getAsJsonArray("jobs")?.forEach { element ->
                        val job = element.asJsonObject
                        val name = job.get("folder_name")?.takeUnless { it.isJsonNull }?.asString
                            ?.takeIf { it.isNotBlank() } ?: return@forEach
                        put(
                            name,
                            JobBoardEntry(
                                labels = job.getAsJsonArray("label_ids")?.mapNotNull { labels[it.asInt] }.orEmpty(),
                                isPending = job.get("is_pending")?.asInt == 1,
                                boardSection = job.get("board_section")?.asInt ?: 0,
                                isDeleted = job.get("is_deleted")?.asInt == 1
                            )
                        )
                    }
                }
                JobBoardSnapshot(labels.values.sortedBy { it.name }, jobs)
            } catch (_: Exception) {
                null
            }
        }
    }
}
