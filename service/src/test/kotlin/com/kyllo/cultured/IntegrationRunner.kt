package com.kyllo.cultured

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation as ClientContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.jackson.JacksonConverter
import io.ktor.serialization.jackson.jackson
import io.ktor.server.testing.testApplication
import java.sql.DriverManager

private val jsonClientConfig: HttpClientConfig<*>.() -> Unit = {
    install(ClientContentNegotiation) {
        jackson {
            registerModule(com.fasterxml.jackson.module.kotlin.KotlinModule.Builder().build())
            setPropertyNamingStrategy(com.fasterxml.jackson.databind.PropertyNamingStrategies.SNAKE_CASE)
            configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
        }
    }
}

/**
 * Runs ONE scenario per JVM (env vars are read at module() time by design).
 * Prints "RESULT <passed> <failed>" for the JUnit launcher. DB + token come
 * from CULTURED_TEST_DB / CULTURED_TOKEN env of this child process only.
 */
const val TOKEN = "test-token"

data class TaskJson(
    val id: String,
    val kind: String,
    val action: String,
    val due_at: String,
    val status: String,
    val overdue: Boolean? = null,
)

class Checker {
    var passed = 0
    var failed = 0

    fun eq(expected: Any?, actual: Any?, what: String) {
        if (expected == actual) passed++ else {
            failed++
            println("FAIL $what: expected <$expected> got <$actual>")
        }
    }

    fun assertTrue(cond: Boolean, what: String) = eq(true, cond, what)
}

fun freshDb() {
    DriverManager.getConnection(System.getenv("CULTURED_TEST_DB")).use { c ->
        c.createStatement().use { st ->
            st.executeUpdate("DROP SCHEMA public CASCADE; CREATE SCHEMA public;")
        }
    }
    Db(System.getenv("CULTURED_TEST_DB")).migrate()
}


fun main(args: Array<String>) {
    val scenario = args.single()
    freshDb()
    val ck = Checker()
    testApplication {
        application {
            module(AppConfig(databaseUrl = System.getenv("CULTURED_TEST_DB"), bearerToken = TOKEN))
        }
        runScenario(scenario, createClient(jsonClientConfig), client, ck)
    }
    println("RESULT ${ck.passed} ${ck.failed}")
    kotlin.system.exitProcess(if (ck.failed == 0) 0 else 1)
}

private suspend fun runScenario(scenario: String, http: HttpClient, raw: HttpClient, ck: Checker) {
    val auth: HttpRequestBuilder.() -> Unit = {
        header(HttpHeaders.Authorization, "Bearer $TOKEN")
    }

    suspend fun createBatch(body: String): String {
        val resp = http.post("/batches") {
            auth()
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        return resp.body<Map<String, String>>().getValue("id")
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun detail(id: String): Map<String, Any> {
        val resp = http.get("/batches/$id") { auth() }
        return resp.body()
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun tasksOf(id: String): List<TaskJson> =
        (detail(id)["tasks"] as List<Map<String, Any>>).map {
            TaskJson(it["id"] as String, it["kind"] as String, it["action"] as String,
                it["due_at"] as String, it["status"] as String)
        }

    @Suppress("UNCHECKED_CAST")
    suspend fun noteOf(id: String, taskId: String): String? =
        (detail(id)["tasks"] as List<Map<String, Any>>).first { it["id"] == taskId }["note"] as String?

    suspend fun postAction(path: String, body: String?): HttpStatusCode {
        val resp = http.post(path) {
            auth()
            if (body != null) {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }
        return resp.status
    }

    when (scenario) {
        "create" -> {
            val id = createBatch("""{"name":"Cyser 1","template":"cider"}""")
            val d = detail(id)
            ck.eq("active", d["status"], "batch status")
            val tasks = tasksOf(id)
            ck.eq(2, tasks.size, "task count") // rack + bottle; no recurring in cider seed
            ck.eq(listOf("Rack to secondary", "Bottle"), tasks.map { it.action }, "actions in due order")
            @Suppress("UNCHECKED_CAST")
            val stages = d["stages"] as List<Map<String, Any>>
            ck.eq(2, stages.size, "stage count")
            ck.eq(listOf(true, false), stages.map { it["active"] }, "first stage active only")
        }
        "advance" -> {
            val id = createBatch("""{"name":"Cider A","template":"cider"}""")
            var tasks = tasksOf(id)
            ck.eq(listOf("pending", "pending"), tasks.map { it.status }, "both pending")
            ck.eq(HttpStatusCode.OK, postAction("/tasks/${tasks[0].id}/complete", """{"note":"racked at 1.010"}"""), "complete 1")
            tasks = tasksOf(id)
            ck.eq(listOf("done", "pending"), tasks.map { it.status }, "first done")
            ck.eq("racked at 1.010", noteOf(id, tasks[0].id), "note stored")
            @Suppress("UNCHECKED_CAST")
            val stages = detail(id)["stages"] as List<Map<String, Any>>
            ck.eq(listOf(false, true), stages.map { it["active"] }, "stage advanced")
            ck.eq(HttpStatusCode.OK, postAction("/tasks/${tasks[1].id}/complete", null), "complete final")
            ck.eq("done", detail(id)["status"], "batch done after final exit")
        }
        "conflict" -> {
            val id = createBatch("""{"name":"Cider B","template":"cider"}""")
            val tasks = tasksOf(id)
            postAction("/tasks/${tasks[0].id}/complete", null)
            ck.eq(HttpStatusCode.Conflict, postAction("/tasks/${tasks[0].id}/complete", null), "double complete 409")
            ck.eq(HttpStatusCode.OK, postAction("/tasks/${tasks[1].id}/skip", """{"note":"oops"}"""), "skip ok")
            ck.eq("skipped", tasksOf(id)[1].status, "skipped status")
            ck.eq("active", detail(id)["status"], "skip does not finish batch")
            ck.eq(HttpStatusCode.NotFound,
                postAction("/tasks/${java.util.UUID.randomUUID()}/complete", null), "unknown task 404")
        }
        "auth" -> {
            createBatch("""{"name":"Old Cider","template":"cider","start_at":"2026-01-01T00:00:00Z"}""")
            val all = http.get("/tasks") { auth() }.body<List<TaskJson>>()
            ck.assertTrue(all.isNotEmpty(), "tasks listed")
            ck.assertTrue(all.all { it.status == "pending" }, "only pending by default")
            val overdue = http.get("/tasks?due=overdue") { auth() }.body<List<TaskJson>>()
            ck.eq(all.map { it.id }.sorted(), overdue.map { it.id }.sorted(), "all overdue for old start")
            ck.assertTrue(overdue.all { it.overdue == true }, "overdue flag")
            ck.eq(HttpStatusCode.Unauthorized, http.get("/tasks").status, "no token 401")
            ck.eq(HttpStatusCode.OK, http.get("/healthz").status, "healthz exempt")
        }
        "badtemplate" -> {
            val r = http.post("/batches") {
                auth()
                contentType(ContentType.Application.Json)
                setBody("""{"name":"X","template":"nope"}""")
            }
            ck.eq(HttpStatusCode.NotFound, r.status, "unknown template 404")
        }
        "emptybody" -> {
            // Regression (controller review 2026-12-28): bodiless POST as curl/browsers send it —
            // NO Content-Length header at all. The in-memory `raw` client omits CL for empty
            // bodies (the real engine sends "0"), so only this path covers receiveNullable's
            // missing-header case; live compose E2E confirmed the same.
            val id = createBatch("""{"name":"Cider E","template":"cider"}""")
            val tasks = tasksOf(id)
            ck.eq(HttpStatusCode.OK, raw.post("/tasks/${tasks[0].id}/complete") { auth() }.status,
                "bodiless complete without Content-Length")
        }
        else -> error("unknown scenario '$scenario'")
    }
}
