// Copyright (C) 2026 SuperAwesomeMagicalMobile
// SPDX-License-Identifier: Apache-2.0

package org.superawesomemagical.places

import android.app.Service
import android.content.Context
import android.content.Intent
import android.location.Address
import android.location.provider.ForwardGeocodeRequest
import android.location.provider.GeocodeProviderBase
import android.location.provider.ReverseGeocodeRequest
import android.os.IBinder
import android.os.OutcomeReceiver
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.Locale

/**
 * Answers Android's own place search (android.location.Geocoder) for every app, from a list on the
 * phone (D109). This app has no internet access and never writes down what was asked.
 */
class PlacesService : Service() {
    private val provider by lazy { Places(this) }

    override fun onBind(intent: Intent): IBinder = provider.binder
}

private class Places(private val context: Context) : GeocodeProviderBase(context, "SamaPlaces") {
    private val book by lazy {
        PlaceBook(
            map("places.tsv"),
            map("names.tsv"),
            table("regions.tsv").associate { (code, name) -> code to name },
            table("countries.tsv"),
        )
    }

    /** Works because Android.bp keeps these files uncompressed in the APK. */
    private fun map(file: String): ByteBuffer = context.assets.openFd(file).use { fd ->
        FileInputStream(fd.fileDescriptor).channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.length)
    }

    private fun table(file: String): List<List<String>> =
        context.assets.open(file).bufferedReader().useLines { lines -> lines.map { it.split('\t') }.toList() }

    override fun onForwardGeocode(request: ForwardGeocodeRequest, callback: OutcomeReceiver<List<Address>, Throwable>) =
        answer(callback) {
            val box = Box(
                request.lowerLeftLatitude, request.lowerLeftLongitude,
                request.upperRightLatitude, request.upperRightLongitude,
            )
            // All zeros is Android's way to say "anywhere".
            val anywhere = box.south == 0.0 && box.west == 0.0 && box.north == 0.0 && box.east == 0.0
            book.find(request.locationName, request.locale, request.maxResults, box.takeUnless { anywhere })
                .map { address(it, request.locale) }
        }

    override fun onReverseGeocode(request: ReverseGeocodeRequest, callback: OutcomeReceiver<List<Address>, Throwable>) =
        answer(callback) {
            listOfNotNull(book.near(request.latitude, request.longitude)).map { address(it, request.locale) }
        }

    /** A bad question must not take the service down for all other apps. */
    private fun answer(callback: OutcomeReceiver<List<Address>, Throwable>, work: () -> List<Address>) {
        val result = runCatching(work)
        result.onSuccess(callback::onResult).onFailure(callback::onError)
    }

    private fun address(place: Place, locale: Locale) = Address(locale).apply {
        latitude = place.latitude
        longitude = place.longitude
        featureName = place.name
        locality = place.name
        adminArea = place.region.ifEmpty { null }
        countryCode = place.country
        countryName = Locale.of("", place.country).getDisplayCountry(locale)
        postalCode = place.postalCode
        // "Concord, NH 03301, United States"; regions elsewhere have no short form people use.
        val region = if (place.country == "US" || place.country == "CA") place.regionCode else place.region
        val regionLine = listOfNotNull(region, place.postalCode).filter { it.isNotEmpty() }.joinToString(" ")
        setAddressLine(0, listOf(place.name, regionLine, countryName).filter { it.isNotEmpty() }.joinToString(", "))
    }
}
