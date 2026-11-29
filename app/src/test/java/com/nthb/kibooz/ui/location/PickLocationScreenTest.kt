package com.nthb.kibooz.ui.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val LAT = -7.96662
private const val LON = 112.63263
private const val ADDRESS = "Jl. Contoh No. 1, Kota Malang"
private const val ADDRESS_MAX = 1000

class PickLocationScreenTest {

    private fun candidate(title: String) = LocationSearchCandidate(title, ADDRESS, LAT, LON)

    @Test
    fun `no match is reported as not found`() {
        assertEquals(SearchOutcome.NotFound, searchOutcome(emptyList()))
    }

    @Test
    fun `one match is picked straight away`() {
        val only = candidate("SDN 1")

        assertEquals(SearchOutcome.Single(only), searchOutcome(listOf(only)))
    }

    @Test
    fun `several matches are offered as a list in the same order`() {
        val matches = listOf(candidate("SDN 1"), candidate("SDN 2"), candidate("SDN 3"))

        assertEquals(SearchOutcome.Many(matches), searchOutcome(matches))
    }

    @Test
    fun `a found address is returned trimmed`() {
        assertEquals(ADDRESS, pickedAddress("  $ADDRESS  ", LAT, LON))
    }

    @Test
    fun `a blank address falls back to the coordinates`() {
        val expected = LocationAddressFormatter.formatCoordinates(LAT, LON)

        assertEquals(expected, pickedAddress("", LAT, LON))
        assertEquals(expected, pickedAddress("   ", LAT, LON))
    }

    @Test
    fun `a long address is cut to the form limit`() {
        val long = "a".repeat(ADDRESS_MAX * 2)

        val result = pickedAddress(long, LAT, LON)

        assertEquals(LocationAddressFormatter.clampAddress(long), result)
        assertTrue(result.length <= ADDRESS_MAX)
    }
}
