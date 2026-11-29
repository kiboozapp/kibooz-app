package com.nthb.kibooz.util

import io.sentry.android.core.SentryAndroidOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val DSN = "https://key@example.ingest.sentry.io/1"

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
    fun `the options send no account data screenshots or view hierarchy`() {
        val options = SentryAndroidOptions()

        configureSentry(options, DSN, "1.2.3")

        assertFalse(options.isSendDefaultPii)
        assertFalse(options.isAttachScreenshot)
        assertFalse(options.isAttachViewHierarchy)
    }

    @Test
    fun `the options carry the dsn the release name and a low trace sample rate`() {
        val options = SentryAndroidOptions()

        configureSentry(options, DSN, "1.2.3")

        assertEquals(DSN, options.dsn)
        assertEquals("com.nthb.kibooz@1.2.3", options.release)
        assertEquals(TRACES_SAMPLE_RATE, options.tracesSampleRate)
        assertTrue(TRACES_SAMPLE_RATE in 0.0..0.1)
    }

    @Test
    fun `the options pin the production environment over any other value`() {
        val options = SentryAndroidOptions().apply { environment = "staging" }

        configureSentry(options, DSN, "1.2.3")

        assertEquals("production", options.environment)
    }
}
