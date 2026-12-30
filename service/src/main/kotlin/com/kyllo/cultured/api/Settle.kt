package com.kyllo.cultured.api

import com.kyllo.cultured.service.BatchService
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.RoutingCall
import java.time.Instant
import java.util.UUID

/** Shared complete/skip handler: bad uuid → 404, non-pending → 409. */
suspend fun RoutingCall.settleTask(service: BatchService, taskId: String, skip: Boolean, note: String?) {
    val id = try {
        UUID.fromString(taskId)
    } catch (e: IllegalArgumentException) {
        respond(HttpStatusCode.NotFound, mapOf("error" to "no such task"))
        return
    }
    try {
        if (skip) service.skipTask(id, note, Instant.now()) else service.completeTask(id, note, Instant.now())
        respond(mapOf("ok" to true))
    } catch (e: BatchService.Conflict) {
        respond(HttpStatusCode.Conflict, mapOf("error" to e.message!!))
    } catch (e: BatchService.NotFound) {
        respond(HttpStatusCode.NotFound, mapOf("error" to e.message!!))
    }
}
