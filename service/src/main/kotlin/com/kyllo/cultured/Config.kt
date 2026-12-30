package com.kyllo.cultured

/**
 * Config stub for the single-user bearer-token owner auth (PLAN.md §3).
 * M0: reads env, exposes nothing; no auth wiring yet.
 */
data class AppConfig(
    val databaseUrl: String?,
    val bearerToken: String?,
) {
    companion object {
        fun fromEnv(): AppConfig = AppConfig(
            databaseUrl = System.getenv("DATABASE_URL"),
            bearerToken = System.getenv("CULTURED_TOKEN"),
        )
    }
}
