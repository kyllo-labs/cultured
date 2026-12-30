package com.kyllo.cultured

import com.fasterxml.jackson.databind.ObjectMapper
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation as ClientContentNegotiation
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.jackson.JacksonConverter
import io.ktor.serialization.jackson.jackson
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import java.sql.DriverManager
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Integration tests on a REAL throwaway Postgres (m1-brief): DB URL comes from
 * CULTURED_TEST_DB env only — never the environment's DATABASE_URL. Without that
 * env var these tests no-op so the unit suite stays green in any lane.
 * The module reads real env vars, so this class forks one short-lived JVM per
 * scenario via `java -cp <test runtime classpath>` (see build.gradle.kts).
 */
class IntegrationTest {
    private val dbUrl = System.getenv("CULTURED_TEST_DB")

    /** True only when this JVM runs the integration suite (gradle sets it; see build.gradle.kts). */
    private val enabled = System.getenv("CULTURED_INTEGRATION") == "1"

    private data class Result(val passed: Int, val failed: Int)

    private fun runScenario(scenario: String): Result {
        // child process: fresh JVM, env set by parent
        val out = ProcessBuilder(
            System.getProperty("java.home") + "/bin/java",
            "-cp", System.getProperty("java.class.path"),
            "com.kyllo.cultured.IntegrationRunnerKt", scenario,
        ).redirectErrorStream(true).start().inputReader().use { it.readText() }
        println(out.trimEnd())
        val m = Regex("RESULT (\\d+) (\\d+)").find(out) ?: error("no result line\n$out")
        return Result(m.groupValues[1].toInt(), m.groupValues[2].toInt())
    }

    private fun check(scenario: String) {
        if (!enabled) return
        require(dbUrl != null) { "CULTURED_INTEGRATION=1 but CULTURED_TEST_DB unset" }
        val r = runScenario(scenario)
        assertEquals(0, r.failed, "$scenario failures")
        assertTrue(r.passed > 0, "$scenario ran nothing")
    }

    @Test
    fun `create batch materializes cider tasks in due order`() = check("create")

    @Test
    fun `complete exit advances stage and final exit completes batch`() = check("advance")

    @Test
    fun `double complete returns 409 while skip marks skipped and unknown task 404`() = check("conflict")

    @Test
    fun `tasks endpoint filters overdue and requires auth`() = check("auth")

    @Test
    fun `unknown template is 404`() = check("badtemplate")

    @Test
    fun `bodiless POST complete works without Content-Length`() = check("emptybody")
}
