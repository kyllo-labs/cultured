package com.kyllo.cultured.repo

import com.kyllo.cultured.domain.BatchStatus
import com.kyllo.cultured.domain.MaterializedStage
import com.kyllo.cultured.domain.MaterializedTask
import com.kyllo.cultured.domain.ProgramSpec
import com.kyllo.cultured.domain.Schedule
import com.kyllo.cultured.domain.StageSpec
import com.kyllo.cultured.domain.TaskKind
import com.kyllo.cultured.domain.TaskStatus
import java.sql.Connection
import java.sql.ResultSet
import java.time.Instant
import java.util.UUID

/** JDBC row shapes (serialization happens at the route layer). */
data class BatchRow(
    val id: UUID,
    val name: String,
    val type: String,
    val status: BatchStatus,
    val startAt: Instant,
    val notes: String?,
    val templateKey: String?,
)

data class StageRow(
    val id: UUID,
    val ord: Int,
    val name: String,
    val startAt: Instant,
    val endAt: Instant,
    val recurringAction: String?,
    val recurringIntervalDays: Int?,
    val exitAction: String?,
    val autoAdvance: Boolean,
    val active: Boolean,
)

data class TaskRow(
    val id: UUID,
    val batchId: UUID,
    val stageId: UUID,
    val kind: TaskKind,
    val action: String,
    val dueAt: Instant,
    val status: TaskStatus,
    val completedAt: Instant?,
    val note: String?,
)

data class TemplateRow(val key: String, val name: String, val type: String, val stages: List<StageSpec>)

class Repository(private val ds: () -> Connection) {

    fun templates(): List<TemplateRow> = ds().use { c ->
        val out = LinkedHashMap<String, MutableList<StageSpec>>()
        val meta = mutableMapOf<String, Pair<String, String>>()
        c.prepareStatement(
            """SELECT t.key, t.name, t.type, s.ord, s.name, s.duration_value, s.duration_unit,
                      s.recurring_action, s.recurring_interval_d, s.exit_action, s.auto_advance
               FROM program_template t JOIN stage s ON s.template_id = t.id
               ORDER BY t.key, s.ord""",
        ).use { ps ->
            ps.executeQuery().use { rs ->
                while (rs.next()) {
                    val key = rs.getString("key")
                    meta[key] = rs.getString("name") to rs.getString("type")
                    out.getOrPut(key) { mutableListOf() } += StageSpec(
                        name = rs.getString(5),
                        durationValue = rs.getInt("duration_value"),
                        durationUnit = rs.getString("duration_unit"),
                        recurringAction = rs.getString("recurring_action"),
                        recurringIntervalDays = rs.getObject("recurring_interval_d") as Int?,
                        exitAction = rs.getString("exit_action"),
                        autoAdvance = rs.getBoolean("auto_advance"),
                    )
                }
            }
        }
        out.map { (key, stages) -> TemplateRow(key, meta[key]!!.first, meta[key]!!.second, stages) }
    }

    fun template(key: String): TemplateRow? = templates().firstOrNull { it.key == key }

    fun insertBatch(id: UUID, name: String, type: String, startAt: Instant, templateKey: String?) {
        ds().use { c ->
            c.prepareStatement(
                "INSERT INTO batch (id, name, type, status, start_at, template_key) VALUES (?, ?, ?, 'active', ?, ?)",
            ).use { ps ->
                ps.setObject(1, id)
                ps.setString(2, name)
                ps.setString(3, type)
                ps.setObject(4, java.sql.Timestamp.from(startAt))
                ps.setString(5, templateKey)
                ps.executeUpdate()
            }
        }
    }

    /** Persists a materialized schedule; first stage is active. */
    fun insertSchedule(batchId: UUID, schedule: Schedule) {
        ds().use { c ->
            c.autoCommit = false
            try {
                c.prepareStatement(
                    """INSERT INTO batch_stage (id, batch_id, ord, name, start_at, end_at,
                         recurring_action, recurring_interval_d, exit_action, auto_advance, active)
                       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                ).use { ps ->
                    for (s in schedule.stages) {
                        ps.setObject(1, UUID.randomUUID())
                        ps.setObject(2, batchId)
                        ps.setInt(3, s.ord)
                        ps.setString(4, s.name)
                        ps.setObject(5, java.sql.Timestamp.from(s.startAt))
                        ps.setObject(6, java.sql.Timestamp.from(s.endAt))
                        ps.setString(7, s.recurringAction)
                        ps.setObject(8, s.recurringIntervalDays)
                        ps.setString(9, s.exitAction)
                        ps.setBoolean(10, s.autoAdvance)
                        ps.setBoolean(11, s.ord == 0)
                        ps.addBatch()
                    }
                    ps.executeBatch()
                }
                c.prepareStatement(
                    "INSERT INTO task (id, batch_id, stage_id, kind, action, due_at, status) " +
                        "VALUES (?, ?, (SELECT b.id FROM batch_stage b WHERE b.batch_id = ? AND b.ord = ?), ?, ?, ?, 'pending')",
                ).use { ps ->
                    for (t in schedule.tasks.sortedBy { it.dueAt }) {
                        ps.setObject(1, UUID.randomUUID())
                        ps.setObject(2, batchId)
                        ps.setObject(3, batchId)
                        ps.setInt(4, t.stageOrd)
                        ps.setString(5, t.kind.name.lowercase())
                        ps.setString(6, t.action)
                        ps.setObject(7, java.sql.Timestamp.from(t.dueAt))
                        ps.addBatch()
                    }
                    ps.executeBatch()
                }
                c.commit()
            } catch (e: Exception) {
                c.rollback()
                throw e
            }
        }
    }

    fun batches(): List<BatchRow> = query(
        "SELECT id, name, type, status, start_at, notes, template_key FROM batch ORDER BY name",
    ) { rs ->
        BatchRow(
            rs.getObject("id") as UUID, rs.getString("name"), rs.getString("type"),
            BatchStatus.valueOf(rs.getString("status").uppercase()),
            rs.getTimestamp("start_at").toInstant(), rs.getString("notes"), rs.getString("template_key"),
        )
    }

    fun batch(id: UUID): BatchRow? = batches().firstOrNull { it.id == id }

    fun stages(batchId: UUID): List<StageRow> = query(
        """SELECT id, ord, name, start_at, end_at, recurring_action, recurring_interval_d,
                  exit_action, auto_advance, active
           FROM batch_stage WHERE batch_id = ? ORDER BY ord""",
        batchId,
    ) { rs ->
        StageRow(
            rs.getObject("id") as UUID, rs.getInt("ord"), rs.getString("name"),
            rs.getTimestamp("start_at").toInstant(), rs.getTimestamp("end_at").toInstant(),
            rs.getString("recurring_action"), rs.getObject("recurring_interval_d") as Int?,
            rs.getString("exit_action"), rs.getBoolean("auto_advance"), rs.getBoolean("active"),
        )
    }

    fun task(id: UUID): TaskRow? = tasks(null).firstOrNull { it.id == id }

    fun tasks(batchId: UUID?): List<TaskRow> = query(
        """SELECT id, batch_id, stage_id, kind, action, due_at, status, completed_at, note
           FROM task ${if (batchId != null) "WHERE batch_id = ?" else ""} ORDER BY due_at""",
        *(listOfNotNull(batchId).toTypedArray()),
    ) { rs ->
        TaskRow(
            rs.getObject("id") as UUID, rs.getObject("batch_id") as UUID, rs.getObject("stage_id") as UUID,
            TaskKind.valueOf(rs.getString("kind").uppercase()), rs.getString("action"),
            rs.getTimestamp("due_at").toInstant(), TaskStatus.valueOf(rs.getString("status").uppercase()),
            rs.getTimestamp("completed_at")?.toInstant(), rs.getString("note"),
        )
    }

    fun completeTask(id: UUID, note: String?, now: Instant): Int = update(
        """UPDATE task SET status = 'done', completed_at = ?, note = COALESCE(?, note)
           WHERE id = ? AND status = 'pending'""",
        java.sql.Timestamp.from(now), note, id,
    )

    fun skipTask(id: UUID, note: String?, now: Instant): Int = update(
        """UPDATE task SET status = 'skipped', completed_at = ?, note = COALESCE(?, note)
           WHERE id = ? AND status = 'pending'""",
        java.sql.Timestamp.from(now), note, id,
    )

    /** Materializes recurring tasks for one stage from its stored start (recompute window). */
    fun materializeRecurringForStage(stage: StageRow, batchId: UUID) {
        val action = stage.recurringAction ?: return
        val interval = stage.recurringIntervalDays ?: return
        var k = 1
        while (true) {
            val due = stage.startAt.plusSeconds(interval.toLong() * 86400L * k)
            if (!due.isBefore(stage.endAt)) break
            update(
                """INSERT INTO task (id, batch_id, stage_id, kind, action, due_at, status)
                   SELECT ?, ?, ?, 'recurring', ?, ?, 'pending'
                   WHERE NOT EXISTS (SELECT 1 FROM task WHERE batch_id = ? AND stage_id = ?
                     AND kind = 'recurring' AND due_at = ?)""",
                UUID.randomUUID(), batchId, stage.id, action, java.sql.Timestamp.from(due), batchId, stage.id, java.sql.Timestamp.from(due),
            )
            k++
        }
    }

    fun activateNextStage(batchId: UUID, currentOrd: Int): StageRow? {
        val next = stages(batchId).firstOrNull { it.ord == currentOrd + 1 } ?: return null
        update("UPDATE batch_stage SET active = true WHERE id = ?", next.id)
        materializeRecurringForStage(next, batchId)
        return next
    }

    fun deactivateStage(stageId: UUID) {
        update("UPDATE batch_stage SET active = false WHERE id = ?", stageId)
    }

    fun setBatchStatus(id: UUID, status: BatchStatus) {
        update("UPDATE batch SET status = ? WHERE id = ?", status.name.lowercase(), id)
    }

    private fun <T> query(sql: String, vararg args: Any?, map: (ResultSet) -> T): List<T> =
        ds().use { c ->
            c.prepareStatement(sql).use { ps ->
                args.forEachIndexed { i, a -> ps.setObject(i + 1, sqlArg(a)) }
                ps.executeQuery().use { rs -> generateSequence { if (rs.next()) map(rs) else null }.toList() }
            }
        }

    private fun update(sql: String, vararg args: Any?): Int = ds().use { c ->
        c.prepareStatement(sql).use { ps ->
            args.forEachIndexed { i, a -> ps.setObject(i + 1, sqlArg(a)) }
            ps.executeUpdate()
        }
    }

    private fun sqlArg(a: Any?): Any? = if (a is Instant) java.sql.Timestamp.from(a) else a
}
