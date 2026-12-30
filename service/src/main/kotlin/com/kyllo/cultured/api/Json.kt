package com.kyllo.cultured.api

import io.ktor.server.request.receive
import io.ktor.server.routing.RoutingCall
import kotlinx.serialization.Serializable

@Serializable data class CreateBatchRequest(val name: String, val template: String, val startAt: String? = null)

@Serializable data class TaskActionRequest(val note: String? = null)

/** Optional-JSON-body helper: POST with no body (or no Content-Length at all) must not fail parsing. */
suspend inline fun <reified T : Any> RoutingCall.receiveNullable(): T? =
    if ((request.headers["Content-Length"]?.toLongOrNull() ?: 0L) > 0L) receive() else null
