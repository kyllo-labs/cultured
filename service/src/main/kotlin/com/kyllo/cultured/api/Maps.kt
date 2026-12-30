package com.kyllo.cultured.api

import com.kyllo.cultured.repo.BatchRow
import com.kyllo.cultured.repo.TaskRow

fun BatchRow.toJson(): Map<String, Any?> = mapOf(
    "id" to id.toString(), "name" to name, "type" to type,
    "status" to status.name.lowercase(), "start_at" to startAt.toString(),
    "notes" to notes, "template" to templateKey,
)

fun TaskRow.toJson(overdue: Boolean = false): Map<String, Any?> = buildMap {
    put("id", id.toString())
    put("batch_id", batchId.toString())
    put("kind", kind.name.lowercase())
    put("action", action)
    put("due_at", dueAt.toString())
    put("status", status.name.lowercase())
    put("completed_at", completedAt?.toString())
    put("note", note)
    if (overdue) put("overdue", true)
}
