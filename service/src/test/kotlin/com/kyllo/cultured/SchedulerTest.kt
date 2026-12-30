package com.kyllo.cultured

import com.kyllo.cultured.domain.MaterializedTask
import com.kyllo.cultured.domain.ProgramSpec
import com.kyllo.cultured.domain.StageSpec
import com.kyllo.cultured.domain.TaskKind
import com.kyllo.cultured.domain.materialize
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SchedulerTest {

    private val t0 = Instant.parse("2026-03-08T12:00:00Z") // US DST spring-forward day, UTC math anyway

    private fun spec(
        name: String,
        value: Int,
        unit: String,
        recurring: String? = null,
        interval: Int? = null,
        exit: String? = null,
        auto: Boolean = true,
    ) = StageSpec(name, value, unit, recurring, interval, exit, auto)

    private val cider = ProgramSpec(
        listOf(
            spec("Primary", 14, "d", exit = "Rack to secondary"),
            spec("Age", 60, "d", exit = "Bottle"),
        ),
    )

    @Test
    fun `cider program materializes two exit tasks at stage ends`() {
        val s = materialize(cider, t0)
        assertEquals(2, s.stages.size)
        assertEquals(t0.plusSeconds(14 * 86400), s.stages[0].endAt)
        assertEquals(s.stages[0].endAt, s.stages[1].startAt)
        assertEquals(t0.plusSeconds(74 * 86400), s.stages[1].endAt)
        assertEquals(
            listOf("Rack to secondary" to 0, "Bottle" to 1),
            s.tasks.map { it.action to it.stageOrd },
        )
        assertTrue(s.tasks.all { it.kind == TaskKind.EXIT })
    }

    @Test
    fun `recurring count - due at start plus k times interval while within stage`() {
        // 30-day stage, every 2 days: k=1..14 (k=15 lands exactly on end → excluded)
        val s = materialize(ProgramSpec(listOf(spec("Rinse", 30, "d", "Wash rind", 2, "Vacuum"))), t0)
        val rec = s.tasks.filter { it.kind == TaskKind.RECURRING }
        assertEquals(14, rec.size)
        assertEquals(t0.plusSeconds(2 * 86400), rec.first().dueAt)
        assertEquals(t0.plusSeconds(28 * 86400), rec.last().dueAt)
        assertEquals(s.stages[0].endAt, s.tasks.first { it.kind == TaskKind.EXIT }.dueAt)
    }

    @Test
    fun `interval larger than stage yields no recurring tasks`() {
        val s = materialize(ProgramSpec(listOf(spec("Rest", 3, "d", "Flip", 7, null))), t0)
        assertTrue(s.tasks.isEmpty())
    }

    @Test
    fun `utc math is dst-free across us spring forward`() {
        // 2026-03-08 is US DST switch; 14 d must be exactly 14*86400 s later in UTC.
        val s = materialize(cider, t0)
        val secs = t0.until(s.stages[0].endAt).seconds
        assertEquals(14L * 86400, secs)
    }

    @Test
    fun `month unit uses calendar months in utc`() {
        val s = materialize(ProgramSpec(listOf(spec("Age", 2, "mo", exit = "Bottle"))), Instant.parse("2026-01-31T00:00:00Z"))
        assertEquals(Instant.parse("2026-03-31T00:00:00Z"), s.stages[0].endAt)
    }

    @Test
    fun `tasks sorted by due follow stage order with mixed kinds`() {
        val s = materialize(
            ProgramSpec(
                listOf(
                    spec("P", 10, "d", "Check", 5, "Rack"),
                    spec("A", 10, "d", null, null, "Bottle"),
                ),
            ),
            t0,
        ).tasks.sortedBy { it.dueAt }
        assertEquals(
            listOf<TaskKind>(TaskKind.RECURRING, TaskKind.EXIT, TaskKind.EXIT),
            s.map { it.kind },
        )
    }

    @Test
    fun `last exit exists on final stage`() {
        val s = materialize(cider, t0)
        val last = s.tasks.maxByOrNull(MaterializedTask::dueAt)!!
        assertEquals("Bottle", last.action)
        assertEquals(1, last.stageOrd)
    }
}
