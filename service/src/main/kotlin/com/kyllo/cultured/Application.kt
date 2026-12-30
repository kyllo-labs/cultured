package com.kyllo.cultured

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.PropertyNamingStrategies
import com.fasterxml.jackson.databind.SerializationFeature
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import com.kyllo.cultured.api.apiRoutes
import com.kyllo.cultured.repo.Repository
import com.kyllo.cultured.service.BatchService
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.jackson.JacksonConverter
import io.ktor.server.application.Application
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.http.ContentType
import java.sql.Connection
import java.sql.DriverManager
import org.flywaydb.core.Flyway
import org.slf4j.event.Level

/**
 * Cultured service — M1 vertical slice: templates, batches, tasks
 * (see docs/PLAN.md §5 M1, docs/m1-brief.md).
 */
fun main() {
    val port = (System.getenv("PORT") ?: "8080").toInt()
    embeddedServer(Netty, port = port, host = "0.0.0.0", module = Application::module)
        .start(wait = true)
}

class Db(val url: String) {
    fun connection(): Connection = DriverManager.getConnection(url)

    fun migrate() {
        Flyway.configure().dataSource(url, null, null).locations("classpath:db/migration")
            .load().migrate()
    }
}

fun Application.module(config: AppConfig = AppConfig.fromEnv()) {
    val db = config.databaseUrl?.takeIf { it.isNotBlank() }?.let(::Db)
    val token = config.bearerToken?.takeIf { it.isNotBlank() }
    if (db != null) {
        db.migrate()
        environment.log.info("migrations applied")
    } else {
        environment.log.warn("DATABASE_URL not set — scaffold mode (no data endpoints)")
    }
    install(CallLogging) {
        level = Level.INFO
    }
    install(ContentNegotiation) {
        register(
            ContentType.Application.Json,
            JacksonConverter(
                ObjectMapper().apply {
                    registerKotlinModule()
                    setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                    disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                },
            ),
        )
    }
    install(StatusPages) {
        exception<BatchService.Conflict> { call, cause ->
            call.respond(HttpStatusCode.Conflict, mapOf("error" to (cause.message ?: "conflict")))
        }
        exception<BatchService.NotFound> { call, cause ->
            call.respond(HttpStatusCode.NotFound, mapOf("error" to (cause.message ?: "not found")))
        }
        exception<Throwable> { call, cause ->
            call.application.environment.log.error("unhandled", cause)
            call.respond(HttpStatusCode.InternalServerError, mapOf("error" to "internal"))
        }
    }
    // Single-user bearer auth (PLAN.md §3); /healthz exempt. No token configured → open (dev/tests).
    if (token != null) {
        install(createApplicationPlugin(name = "BearerAuth") {
            onCall { call ->
                val path = call.request.local.uri.substringBefore('?')
                if (path != "/healthz") {
                    val header = call.request.headers[HttpHeaders.Authorization]
                    if (header != "Bearer $token") {
                        call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "unauthorized"))
                    }
                }
            }
        })
    }
    routing {
        get("/healthz") {
            call.respondText("ok")
        }
        if (db != null) {
            val repo = Repository(db::connection)
            apiRoutes(repo, BatchService(repo))
        }
    }
}
