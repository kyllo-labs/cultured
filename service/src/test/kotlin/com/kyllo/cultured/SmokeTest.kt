package com.kyllo.cultured

import kotlin.test.Test
import kotlin.test.assertTrue

class SmokeTest {
    @Test
    fun configFromEnvReads() {
        // M0 smoke: domain package is pure, config stub constructs.
        // Empty strings (test-task scrub of DATABASE_URL) count as unset.
        val cfg = AppConfig.fromEnv()
        assertTrue(cfg.databaseUrl.isNullOrEmpty())
    }
}
