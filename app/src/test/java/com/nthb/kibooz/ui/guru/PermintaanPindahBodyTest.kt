package com.nthb.kibooz.ui.guru

import com.nthb.kibooz.R
import com.nthb.kibooz.data.remote.ClassMoveRequest
import com.nthb.kibooz.data.remote.OutageKind
import org.junit.Assert.assertEquals
import org.junit.Test

class PermintaanPindahBodyTest {

    private val request = ClassMoveRequest("r1", "s1", "Rani", "2026-11-25T07:05:00Z")

    @Test
    fun `the first load shows only the loader`() {
        val body = permintaanPindahBody(PermintaanPindahState())

        assertEquals(PermintaanPindahBody(loading = true, outage = false, error = false, empty = false, list = false), body)
    }

    @Test
    fun `an empty answer shows only the empty note`() {
        val body = permintaanPindahBody(PermintaanPindahState(loading = false))

        assertEquals(PermintaanPindahBody(loading = false, outage = false, error = false, empty = true, list = false), body)
    }

    @Test
    fun `requests show the list and hide the loader while they refresh`() {
        val body = permintaanPindahBody(PermintaanPindahState(loading = true, requests = listOf(request)))

        assertEquals(PermintaanPindahBody(loading = false, outage = false, error = false, empty = false, list = true), body)
    }

    @Test
    fun `a failed load without requests shows the error box`() {
        val body = permintaanPindahBody(PermintaanPindahState(loading = false, loadError = R.string.error_network))

        assertEquals(PermintaanPindahBody(loading = false, outage = false, error = true, empty = false, list = false), body)
    }

    @Test
    fun `a server outage shows the outage card instead of the error box`() {
        val state = PermintaanPindahState(loading = false, loadError = R.string.error_network, outage = OutageKind.UNAVAILABLE)

        assertEquals(PermintaanPindahBody(loading = false, outage = true, error = false, empty = false, list = false), permintaanPindahBody(state))
    }

    @Test
    fun `an error with requests already on screen keeps the list and shows no error`() {
        val state = PermintaanPindahState(loading = false, requests = listOf(request), loadError = R.string.error_network)

        assertEquals(PermintaanPindahBody(loading = false, outage = false, error = false, empty = false, list = true), permintaanPindahBody(state))
    }
}
