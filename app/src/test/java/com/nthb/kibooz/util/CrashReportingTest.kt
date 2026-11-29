package com.nthb.kibooz.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val DSN = "https://key@example.ingest.sentry.io/1"
private const val HOST = "https://kibooz-api.example.org"

class CrashReportingTest {

    @Test
    fun `reporting is off in debug builds even with a dsn`() {
        assertFalse(crashReportingEnabled(isDebug = true, dsn = DSN))
    }

    @Test
    fun `reporting is off in a release build without a dsn`() {
        assertFalse(crashReportingEnabled(isDebug = false, dsn = ""))
        assertFalse(crashReportingEnabled(isDebug = false, dsn = "   "))
    }

    @Test
    fun `reporting is on in a release build with a dsn`() {
        assertTrue(crashReportingEnabled(isDebug = false, dsn = DSN))
    }

    @Test
    fun `the query and the fragment of a url are dropped`() {
        assertEquals("$HOST/api/v1/classes", scrubUrl("$HOST/api/v1/classes?token=abc&page=2#top"))
    }

    @Test
    fun `numeric uuid and class code segments become placeholders`() {
        assertEquals("$HOST/api/v1/classes/:id/students", scrubUrl("$HOST/api/v1/classes/XF9AKWYF/students"))
        assertEquals("$HOST/api/v1/children/:id", scrubUrl("$HOST/api/v1/children/12345"))
        assertEquals(
            "$HOST/api/v1/users/:id",
            scrubUrl("$HOST/api/v1/users/123e4567-e89b-12d3-a456-426614174000")
        )
    }

    @Test
    fun `plain path names stay readable`() {
        assertEquals("$HOST/api/v1/leaderboard", scrubUrl("$HOST/api/v1/leaderboard"))
    }

    @Test
    fun `a url without a path or a scheme is returned without its tail`() {
        assertEquals(HOST, scrubUrl("$HOST?x=1"))
        assertEquals("/local/path", scrubUrl("/local/path?x=1"))
    }
}
