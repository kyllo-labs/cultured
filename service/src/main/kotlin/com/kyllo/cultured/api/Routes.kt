package com.kyllo.cultured.api

import com.kyllo.cultured.repo.Repository
import com.kyllo.cultured.service.BatchService
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import java.time.Instant
import java.util.UUID

/** M1 endpoints. Assumes bearer auth + status-pages wrappers installed upstream. */
fun Route.apiRoutes(repo: Repository, service: BatchService) {
    get("/templates") {
        call.respond(
            repo.templates().map { t ->
                mapOf(
                    "key" to t.key, "name" to t.name, "type" to t.type,
                    "stages" to t.stages.map {
                        mapOf(
                            "name" to it.name,
                            "duration" to "${it.durationValue}${it.durationUnit}",
                            "recurring" to it.recurringAction,
                            "exit" to it.exitAction,
                        )
                    },
                )
            },
        )
    }

    post("/batches") {
        val req = call.receiveNullable<CreateBatchRequest>()
        if (req == null || req.name.isBlank()) {
            call.respond(io.ktor.http.HttpStatusCode.BadRequest, mapOf("error" to "name and template required"))
            return@post
        }
        val start = req.startAt?.let { java.time.Instant.parse(it) } ?: java.time.Instant.now()
        val id = service.createBatch(req.name.trim(), req.template, start)
        call.respond(io.ktor.http.HttpStatusCode.Created, mapOf("id" to id.toString()))
    }

    get("/batches") {
        call.respond<List<Map<String, Any?>>>(repo.batches().map { it.toJson() })
    }

    get("/batches/{id}") {
        val id = java.util.UUID.fromString(call.parameters["id"]!!)
        val batch = repo.batch(id) ?: run {
            call.respond(io.ktor.http.HttpStatusCode.NotFound, mapOf("error" to "no such batch"))
            return@get
        }
        call.respond(
            batch.toJson() +
                ("stages" to repo.stages(id).map { s ->
                    mapOf(
                        "ord" to s.ord, "name" to s.name, "start_at" to s.startAt.toString(),
                        "end_at" to s.endAt.toString(), "active" to s.active,
                    )
                }) +
                ("tasks" to repo.tasks(id).map { it.toJson() }),
        )
    }

    get("/tasks") {
        val status = call.parameters["status"]
        val due = call.parameters["due"] // "today" | "overdue" (M1 minimal filter set)
        val now = Instant.now()
        // UTC calendar-day window for due=today (user tz display is M3; PLAN §2)
        val dayStart = Instant.ofEpochSecond(now.epochSecond / 86_400 * 86_400)
        val dayEnd = dayStart.plusSeconds(86_400)
        var rows = repo.tasks(null)
        if (status != null) rows = rows.filter { it.status.name.lowercase() == status }
        else rows = rows.filter { it.status == com.kyllo.cultured.domain.TaskStatus.PENDING }
        when (due) {
            "overdue" -> rows = rows.filter { it.dueAt.isBefore(now) }
            "today" -> rows = rows.filter { it.dueAt >= dayStart && it.dueAt < dayEnd }
        }
        call.respond(rows.sortedBy { it.dueAt }.map { it.toJson(overdue = it.dueAt.isBefore(now)) })
    }

    post("/tasks/{id}/complete") {
        call.settleTask(service, call.parameters["id"]!!, skip = false, note = call.receiveNullable<TaskActionRequest>()?.note)
    }

    post("/tasks/{id}/skip") {
        call.settleTask(service, call.parameters["id"]!!, skip = true, note = call.receiveNullable<TaskActionRequest>()?.note)
    }
}
