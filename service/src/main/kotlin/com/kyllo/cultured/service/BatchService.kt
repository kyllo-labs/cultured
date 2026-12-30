package com.kyllo.cultured.service

import com.kyllo.cultured.domain.BatchStatus
import com.kyllo.cultured.domain.TaskKind
import com.kyllo.cultured.domain.TaskStatus
import com.kyllo.cultured.domain.materialize
import com.kyllo.cultured.repo.Repository
import java.time.Instant
import java.util.UUID

/** Domain actions over the repository. Throws for route layer to map to HTTP. */
class BatchService(private val repo: Repository) {

    class NotFound(message: String) : Exception(message)
    class Conflict(message: String) : Exception(message)

    fun createBatch(name: String, templateKey: String, startAt: Instant): UUID {
        val tpl = repo.template(templateKey) ?: throw NotFound("unknown template '$templateKey'")
        val id = UUID.randomUUID() // v7 arrives with a dedicated id helper later; plain UUID in M1
        repo.insertBatch(id, name, tpl.type, startAt, tpl.key)
        val program = com.kyllo.cultured.domain.ProgramSpec(tpl.stages)
        repo.insertSchedule(id, materialize(program, startAt))
        return id
    }

    /** Completes a pending task; exit task advances the stage; final exit → batch done. */
    fun completeTask(taskId: UUID, note: String?, now: Instant) = settle(taskId, note, now, skip = false)

    /** Skips a pending task (R4: distinct action); skipping an exit does NOT advance. */
    fun skipTask(taskId: UUID, note: String?, now: Instant) = settle(taskId, note, now, skip = true)

    private fun settle(taskId: UUID, note: String?, now: Instant, skip: Boolean) {
        val task = repo.task(taskId) ?: throw NotFound("no such task")
        if (task.status != TaskStatus.PENDING) throw Conflict("task is ${task.status.name.lowercase()}")
        val changed = if (skip) repo.skipTask(task.id, note, now) else repo.completeTask(task.id, note, now)
        if (changed == 0) throw Conflict("task is no longer pending")
        if (skip || task.kind != TaskKind.EXIT) return
        val stage = repo.stages(task.batchId).first { it.id == task.stageId }
        repo.deactivateStage(stage.id)
        val next = repo.activateNextStage(task.batchId, stage.ord)
        if (next == null) repo.setBatchStatus(task.batchId, BatchStatus.DONE)
    }
}
