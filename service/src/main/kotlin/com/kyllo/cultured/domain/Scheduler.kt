package com.kyllo.cultured.domain

import java.time.Duration
import java.time.Instant

/**
 * Pure scheduler (PLAN.md §1–§2): copies a program template into materialized
 * batch stages + tasks from a start instant. No I/O, all UTC instants.
 */

data class StageSpec(
    val name: String,
    val durationValue: Int,
    val durationUnit: String, // h | d | wk | mo
    val recurringAction: String?,
    val recurringIntervalDays: Int?,
    val exitAction: String?,
    val autoAdvance: Boolean,
)

data class ProgramSpec(val stages: List<StageSpec>) {
    init {
        require(stages.isNotEmpty()) { "program needs at least one stage" }
    }
}

enum class TaskKind { RECURRING, EXIT }

enum class TaskStatus { PENDING, DONE, SKIPPED }

enum class BatchStatus { ACTIVE, DONE, DROPPED }

data class MaterializedStage(
    val ord: Int,
    val name: String,
    val startAt: Instant,
    val endAt: Instant,
    val recurringAction: String?,
    val recurringIntervalDays: Int?,
    val exitAction: String?,
    val autoAdvance: Boolean,
)

data class MaterializedTask(
    val stageOrd: Int,
    val kind: TaskKind,
    val action: String,
    val dueAt: Instant,
)

data class Schedule(val stages: List<MaterializedStage>, val tasks: List<MaterializedTask>)

/**
 * Materializes a schedule: for each stage, start = previous end (first = startAt);
 * recurring tasks at start + k*interval while strictly within the stage (k>=1);
 * exit task due at stage end. Month durations use calendar arithmetic (UTC).
 */
fun materialize(program: ProgramSpec, startAt: Instant): Schedule {
    val stages = mutableListOf<MaterializedStage>()
    val tasks = mutableListOf<MaterializedTask>()
    var cursor = startAt
    for ((idx, spec) in program.stages.withIndex()) {
        val end = advance(cursor, spec)
        val stage = MaterializedStage(
            ord = idx,
            name = spec.name,
            startAt = cursor,
            endAt = end,
            recurringAction = spec.recurringAction,
            recurringIntervalDays = spec.recurringIntervalDays,
            exitAction = spec.exitAction,
            autoAdvance = spec.autoAdvance,
        )
        stages += stage
        if (spec.recurringAction != null && spec.recurringIntervalDays != null) {
            val interval = Duration.ofDays(spec.recurringIntervalDays.toLong())
            var k = 1
            while (true) {
                val due = cursor.plus(interval.multipliedBy(k.toLong()))
                if (!due.isBefore(end)) break
                tasks += MaterializedTask(idx, TaskKind.RECURRING, spec.recurringAction, due)
                k++
            }
        }
        if (spec.exitAction != null) {
            tasks += MaterializedTask(idx, TaskKind.EXIT, spec.exitAction, end)
        }
        cursor = end
    }
    return Schedule(stages, tasks)
}

private fun advance(from: Instant, spec: StageSpec): Instant = when (spec.durationUnit) {
    "h" -> from.plus(Duration.ofHours(spec.durationValue.toLong()))
    "d" -> from.plus(Duration.ofDays(spec.durationValue.toLong()))
    "wk" -> from.plus(Duration.ofDays(7L * spec.durationValue))
    "mo" -> from.atZone(java.time.ZoneOffset.UTC).plusMonths(spec.durationValue.toLong()).toInstant()
    else -> error("unknown duration unit '${spec.durationUnit}'")
}
