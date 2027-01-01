// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.places

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.util.Locale

/** Runs on the real list, the one in the app. */
class PlaceBookTest {
    private fun find(text: String, locale: Locale = Locale.US, box: Box? = null) =
        book.find(text, locale, 5, box).map { "${it.name}, ${it.regionCode}, ${it.country}" }

    private fun first(text: String, locale: Locale = Locale.US) = find(text, locale).firstOrNull()

    @Test
    fun townWithRegion() {
        for (text in listOf("Concord, NH", "concord nh", "Concord, New Hampshire", "Concord New Hampshire USA",
            "Concord, NH 03301", "Concord NH 03301-1234", " Concord , nh, United States")) {
            assertEquals(text, listOf("Concord, NH, US"), find(text))
        }
        assertEquals("Washington, DC, US", first("Washington, D.C."))
        assertEquals("Winston-Salem, NC, US", first("winston salem north carolina"))
    }

    @Test
    fun famousTowns() {
        assertEquals("New York City, NY, US", first("New York"))
        assertEquals("New York City, NY, US", first("New York, NY"))
        assertEquals(1, book.find("New York", Locale.US, 5).count { it.regionCode == "NY" })
        assertEquals("London, GB", first("London")?.replace(", ENG", ""))
        assertEquals("London, ON, CA", first("London, Ontario"))
        assertEquals("FR", first("Paris")?.takeLast(2))
        assertEquals("Paris, TX, US", first("Paris, Texas"))
        assertEquals("FR", first("Paris France")?.takeLast(2))
        assertEquals("GB", first("Manchester, UK")?.takeLast(2))
        assertEquals("GB", first("Cambridge, England")?.takeLast(2))
    }

    @Test
    fun partsOfTowns() {
        assertEquals("NY", first("Brooklyn, NY")?.split(", ")?.get(1))
        assertEquals("NY", first("Brooklyn")?.split(", ")?.get(1))
        assertEquals("Paris, 11, FR", first("Paris"))
    }

    @Test
    fun yourOwnCountryFirst() {
        assertEquals("Portsmouth, NH, US", find("Portsmouth").first { it.endsWith("NH, US") })
        assertEquals("US", first("Manchester", Locale.US)?.takeLast(2))
        assertEquals("GB", first("Manchester", Locale.UK)?.takeLast(2))
    }

    @Test
    fun otherSpellings() {
        assertEquals(first("St. Louis, MO"), first("Saint Louis, Missouri"))
        assertEquals("St. Louis, MO, US", first("st louis mo"))
        assertEquals("CA", first("Montréal")?.takeLast(2))
        assertEquals(first("Montréal"), first("montreal"))
        assertEquals("Munich, 02, DE", first("München"))
        assertEquals("DE", first("Munich, Deutschland", Locale.GERMANY)?.takeLast(2))
        assertEquals("Coeur d'Alene, ID, US", first("coeur dalene, idaho"))
    }

    @Test
    fun postalCodes() {
        val zip = book.find("03301", Locale.US, 5).single()
        assertEquals("Concord", zip.name)
        assertEquals("03301", zip.postalCode)
        assertEquals(43.2, zip.latitude, 0.1)
        assertEquals(find("03301"), find("03301-1234"))
        assertEquals("ON", book.find("K1A 0B1", Locale.CANADA, 5).single().regionCode)
        assertEquals(emptyList<String>(), find("03301, Germany"))
        assertEquals(emptyList<String>(), find("00000"))
    }

    @Test
    fun smallTownsFromThePostalList() {
        val town = book.find("Barrington, NH", Locale.US, 5).single()
        assertEquals("Barrington", town.name)
        assertNull(town.postalCode)
    }

    @Test
    fun nothingInsteadOfAGuess() {
        for (text in listOf("", " ", ",", ",,NH", "12 Main Street, Concord, NH", "12 Main Street Concord NH",
            "Concord, Atlantis", "zzzz", "\t", "\u0000", "🙂", "x".repeat(5000), "a,".repeat(300))) {
            assertEquals(text, emptyList<String>(), find(text))
        }
    }

    @Test
    fun boxAndLimit() {
        assertEquals(1, book.find("Springfield", Locale.US, 1).size)
        assertTrue(find("Springfield").size == 5)
        assertEquals(listOf("Concord, NH, US"), find("Concord", box = Box(42.7, -71.8, 43.9, -70.6)))
        // Fiji's islands are on both sides of the date line.
        assertEquals("FJ", find("Suva", box = Box(-21.0, 176.0, -12.0, -178.0)).single().takeLast(2))
    }

    @Test
    fun whatIsHere() {
        fun near(lat: Double, lon: Double) = book.near(lat, lon)?.let { "${it.name} ${it.regionCode} ${it.postalCode}" }
        assertEquals("Concord NH 03301", near(43.207, -71.538))
        assertEquals("New York City NY", near(40.748, -73.986)?.dropLast(6))
        assertEquals("Hoboken NJ 07030", near(40.744, -74.032))
        assertEquals("Paris", book.near(48.86, 2.34)?.name)
        assertNull(book.near(48.86, 2.34)?.postalCode)
        assertNull(book.near(0.0, -30.0))
        assertNull(book.near(90.0, 0.0))
        assertNull(book.near(-90.0, 180.0))
    }

    /** The script and the app must shorten names the same way, or places can't be found. */
    @Test
    fun everyPlaceIsFoundByItsOwnName() {
        val missing = text("places.tsv").lineSequence().filter { it.isNotEmpty() }.map { it.split('\t') }
            .filter { it[3] != "z" }.map { it[4] }.distinct()
            .filter { PlaceBook.simplify(it) !in keys }.toList()
        assertEquals(emptyList<String>(), missing)
    }

    companion object {
        private fun bytes(file: String) = PlaceBookTest::class.java.getResourceAsStream("/$file")!!.readBytes()
        private fun text(file: String) = bytes(file).toString(Charsets.UTF_8)
        private fun table(file: String) = text(file).trim().lines().map { it.split('\t') }

        private val keys by lazy { table("names.tsv").map { it[0] }.toSet() }
        private val book by lazy {
            PlaceBook(
                ByteBuffer.wrap(bytes("places.tsv")), ByteBuffer.wrap(bytes("names.tsv")),
                table("regions.tsv").associate { (code, name) -> code to name }, table("countries.tsv"),
            )
        }
    }
}
