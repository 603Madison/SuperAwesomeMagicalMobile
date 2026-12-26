// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.places

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.text.Normalizer
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sqrt

/** A town, part of a town or postal code area. */
data class Place(
    val latitude: Double,
    val longitude: Double,
    val people: Int,
    val name: String,
    val regionCode: String,
    val region: String,
    val country: String,
    /** Only when the postal code itself was looked up, or for the nearest one to a spot. */
    val postalCode: String? = null,
)

/** Where a search may find something. */
class Box(val south: Double, val west: Double, val north: Double, val east: Double) {
    fun contains(place: Place): Boolean =
        place.latitude in south..north &&
            // West is bigger than east when the box crosses the date line.
            if (west <= east) place.longitude in west..east else place.longitude >= west || place.longitude <= east
}

/**
 * Finds towns and postal codes in the lists made by build/places-data (D109), which describes the
 * files. Nothing is loaded: it reads the parts it needs straight from storage.
 *
 * It only answers when it knows. A street address finds nothing, instead of the middle of the town.
 */
class PlaceBook(
    places: ByteBuffer,
    names: ByteBuffer,
    private val regions: Map<String, String>,
    countries: List<List<String>>,
) {
    private val places = Lines(places)
    private val names = Lines(names)
    private val countryNames: Map<String, Set<String>> = countries.associate { (code, three, name) ->
        code to setOf(simplify(code), simplify(three), simplify(name)) + OTHER_COUNTRY_NAMES[code].orEmpty()
    }

    fun find(text: String, locale: Locale, max: Int, box: Box? = null): List<Place> {
        val parts = text.take(MAX_TEXT).split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }
        val first = parts.firstOrNull() ?: return emptyList()
        val code = postalKey(first)
        val rest = parts.drop(1).map { words(withoutZip(it)) }.filter { it.isNotEmpty() }
        val found = when {
            code != null -> named(code).filter { it.postalCode != null }.within(rest, locale)
            rest.isNotEmpty() -> named(simplify(first)).filter { it.postalCode == null }.within(rest, locale)
            else -> findInOnePart(words(withoutZip(first)), locale)
        }
        val simple = simplify(first)
        val towns = found.filter { it.people > 0 }
        return found.asSequence()
            // The post office's "New York" is the town "New York City", which is already there.
            .filter { it.people > 0 || it.postalCode != null || towns.none { town -> isNextTo(it, town) } }
            .filter { box == null || box.contains(it) }
            .sortedByDescending { score(it, simple, locale) }
            .distinctBy { listOf(simplify(it.name), it.regionCode, it.country) }
            .take(max)
            .toList()
    }

    /** "Concord", or without a comma "Concord NH" and "Paris France". */
    private fun findInOnePart(words: List<String>, locale: Locale): List<Place> {
        for (length in words.size downTo maxOf(1, words.size - MAX_REGION_WORDS)) {
            val rest = words.drop(length)
            val found = named(words.take(length).joinToString(" "))
                .filter { it.postalCode == null }
                .within(if (rest.isEmpty()) emptyList() else listOf(rest), locale)
            if (found.isNotEmpty()) return found
        }
        return emptyList()
    }

    private fun isNextTo(a: Place, b: Place) =
        a.country == b.country && abs(a.latitude - b.latitude) < NEXT_TO && abs(a.longitude - b.longitude) < NEXT_TO

    private fun List<Place>.within(rest: List<List<String>>, locale: Locale) =
        filter { place -> rest.all { isIn(place, it, locale) } }

    /** Whether [words] is the place's region, its country, or one after the other ("NH USA"). */
    private fun isIn(place: Place, words: List<String>, locale: Locale): Boolean {
        fun region(w: List<String>) = w.joinToString(" ").let {
            it.isNotEmpty() && (it == simplify(place.region) || it == simplify(place.regionCode))
        }
        fun country(w: List<String>) = w.joinToString(" ").let {
            it in countryNames[place.country].orEmpty() ||
                it == simplify(Locale.of("", place.country).getDisplayCountry(locale))
        }
        return region(words) || country(words) ||
            (1 until words.size).any { region(words.take(it)) && country(words.drop(it)) }
    }

    /** Big towns first, but one in your own country may be ten times smaller. */
    private fun score(place: Place, simple: String, locale: Locale): Double {
        var score = place.people + 500.0
        if (place.country == locale.country) score *= 10
        // Found by another of its names, like "New York" for New York City.
        if (!simple.startsWith(simplify(place.name))) score /= 10
        return score
    }

    private fun named(key: String): List<Place> {
        if (key.isEmpty()) return emptyList()
        val wanted = key.toByteArray()
        val found = ArrayList<Place>()
        var at = names.firstWhere { names.compareField(it, wanted) >= 0 }
        while (at < names.size && names.compareField(at, wanted) == 0) {
            val fields = names.fields(at)
            val place = place(fields[1].toInt())
            // A town that's only in the postal list, found by its name and not by its code.
            found += if (place.postalCode != null && simplify(place.postalCode) != key) place.copy(postalCode = null) else place
            at = names.next(at)
        }
        return found
    }

    /** The town at a spot, with the nearest US ZIP code. Null in the middle of nowhere. */
    fun near(latitude: Double, longitude: Double): Place? {
        val lat = (latitude * UNITS).toInt()
        val reach = (REACH_KM / KM_PER_DEGREE * UNITS).toInt()
        val kmPerLon = KM_PER_DEGREE * cos(latitude * PI / 180)
        var town = -1
        var best = Double.MAX_VALUE
        var zip = -1
        var zipKm = ZIP_REACH_KM
        var at = places.firstWhere { places.number(it, 0) >= lat - reach }
        while (at < places.size) {
            val placeLat = places.number(at, 0)
            if (placeLat > lat + reach) break
            var east = abs(places.number(at, 1) / UNITS - longitude)
            if (east > 180) east = 360 - east
            val km = hypot((placeLat / UNITS - latitude) * KM_PER_DEGREE, east * kmPerLon)
            if (km <= REACH_KM) {
                when (places.letter(at, 3)) {
                    'p' -> {
                        // Big towns reach further from their middle than small ones.
                        val distance = km / (2 + sqrt(places.number(at, 2).toDouble()) / 200)
                        if (distance < best) {
                            best = distance
                            town = at
                        }
                    }
                    'z' -> if (km < zipKm && places.letter(at, 7) in '0'..'9') {
                        zipKm = km
                        zip = at
                    }
                }
            }
            at = places.next(at)
        }
        if (town < 0) return null
        val place = place(town)
        val code = if (zip >= 0 && place.country == "US") place(zip).postalCode else null
        return place.copy(postalCode = code)
    }

    private fun place(at: Int): Place {
        val f = places.fields(at)
        return Place(
            f[0].toInt() / UNITS, f[1].toInt() / UNITS, f[2].toInt(), f[4],
            f[5], regions["${f[6]}.${f[5]}"].orEmpty(), f[6], f[7].ifEmpty { null },
        )
    }

    /** Lines of tab-separated fields, sorted by the first one. A line is known by where it starts. */
    private class Lines(private val bytes: ByteBuffer) {
        val size = bytes.limit()

        fun next(at: Int): Int {
            var i = at
            while (i < size && bytes.get(i) != NEWLINE) i++
            return i + 1
        }

        /** The first line for which [test] is true; it must be true for all lines after it too. */
        fun firstWhere(test: (Int) -> Boolean): Int {
            var low = 0
            var high = size
            while (low < high) {
                var middle = (low + high) / 2
                while (middle > low && bytes.get(middle - 1) != NEWLINE) middle--
                if (test(middle)) high = middle else low = next(middle)
            }
            return low
        }

        private fun field(at: Int, index: Int): Int {
            var i = at
            var left = index
            while (left > 0) if (bytes.get(i++) == TAB) left--
            return i
        }

        fun letter(at: Int, index: Int): Char = bytes.get(field(at, index)).toInt().toChar()

        fun number(at: Int, index: Int): Int {
            var i = field(at, index)
            val negative = bytes.get(i) == '-'.code.toByte()
            if (negative) i++
            var value = 0
            while (bytes.get(i) != TAB) value = value * 10 + (bytes.get(i++) - '0'.code)
            return if (negative) -value else value
        }

        fun fields(at: Int): List<String> {
            val line = ByteArrayOutputStream()
            var i = at
            while (i < size && bytes.get(i) != NEWLINE) line.write(bytes.get(i++).toInt())
            return line.toString(Charsets.UTF_8).split('\t')
        }

        /** The line's first field against [wanted], in the order of the file. */
        fun compareField(at: Int, wanted: ByteArray): Int {
            for (i in wanted.indices) {
                val here = bytes.get(at + i)
                if (here == TAB) return -1
                val difference = (here.toInt() and 0xff) - (wanted[i].toInt() and 0xff)
                if (difference != 0) return difference
            }
            return if (bytes.get(at + wanted.size) == TAB) 0 else 1
        }
    }

    companion object {
        private const val NEWLINE = '\n'.code.toByte()
        private const val TAB = '\t'.code.toByte()
        private const val UNITS = 10000.0
        private const val KM_PER_DEGREE = 111.2
        private const val REACH_KM = 50.0
        private const val ZIP_REACH_KM = 25.0
        private const val NEXT_TO = 0.2
        private const val MAX_TEXT = 200
        private const val MAX_REGION_WORDS = 4

        private val OTHER_COUNTRY_NAMES = mapOf(
            "US" to setOf("america", "united states of america"),
            "GB" to setOf("uk", "great britain", "britain"),
            "NL" to setOf("holland"),
        )
        private val ZIP = Regex("""\d{5}(-\d{4})?""")
        private val ZIP_AT_END = Regex("""(^|\s)\d{5}(-\d{4})?$""")
        private val CANADIAN = Regex("""([A-Za-z]\d[A-Za-z])(\s?\d[A-Za-z]\d)?""")

        /** What a US ZIP code or Canadian postal code is listed under, or null if it's neither. */
        private fun postalKey(text: String): String? = when {
            ZIP.matches(text) -> text.take(5)
            else -> CANADIAN.matchEntire(text)?.groupValues?.get(1)?.lowercase(Locale.ROOT)
        }

        private fun withoutZip(text: String) = text.replace(ZIP_AT_END, "")

        private fun words(text: String) = simplify(text).split(' ').filter { it.isNotEmpty() }

        private val LETTERS = mapOf(
            'ß' to "ss", 'ø' to "o", 'ł' to "l", 'đ' to "d", 'ð' to "d", 'þ' to "th",
            'æ' to "ae", 'œ' to "oe", 'ı' to "i",
        )
        private val WORDS = mapOf("saint" to "st", "sainte" to "ste", "mount" to "mt", "fort" to "ft")

        /** "Saint-Jérôme" and "St. Jerome" are both "st jerome". Keep in step with build/places-data. */
        fun simplify(name: String): String {
            val out = StringBuilder()
            for (c in Normalizer.normalize(name, Normalizer.Form.NFKD).lowercase(Locale.ROOT)) {
                when {
                    c in "'’‘ʻʼ`." || Character.getType(c) in MARKS -> Unit
                    c in LETTERS -> out.append(LETTERS[c])
                    c.isLetterOrDigit() -> out.append(c)
                    else -> out.append(' ')
                }
            }
            return out.split(' ').filter { it.isNotEmpty() }.joinToString(" ") { WORDS[it] ?: it }
        }

        private val MARKS = setOf(
            Character.NON_SPACING_MARK.toInt(), Character.COMBINING_SPACING_MARK.toInt(), Character.ENCLOSING_MARK.toInt(),
        )
    }
}
