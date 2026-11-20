package pt.ceu.app.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.gms.tasks.Task
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Posição aproximada do dispositivo (ACCESS_COARSE_LOCATION) e nome da localidade. */
@Singleton
class DeviceLocationSource @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    data class Fix(
        val latitude: Double,
        val longitude: Double,
        val name: String?,
        val region: String?,
        val country: String?,
    )

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission") // verificado em hasPermission()
    suspend fun currentFix(): Fix? {
        if (!hasPermission()) return null
        val client = LocationServices.getFusedLocationProviderClient(context)
        val location = withTimeoutOrNull(10_000) {
            val cts = CancellationTokenSource()
            client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token).awaitOrNull(cts)
        } ?: client.lastLocation.awaitOrNull(null)
        location ?: return null
        return reverseGeocode(location)
    }

    @Suppress("DEPRECATION") // a versão assíncrona só existe a partir da API 33
    private suspend fun reverseGeocode(location: Location): Fix = withContext(Dispatchers.IO) {
        val address = runCatching {
            if (!Geocoder.isPresent()) null
            else Geocoder(context, Locale.forLanguageTag("pt-PT"))
                .getFromLocation(location.latitude, location.longitude, 1)
                ?.firstOrNull()
        }.getOrNull()
        Fix(
            latitude = location.latitude,
            longitude = location.longitude,
            name = address?.locality ?: address?.subAdminArea ?: address?.adminArea,
            region = address?.adminArea,
            country = address?.countryName,
        )
    }

    private suspend fun <T> Task<T>.awaitOrNull(cts: CancellationTokenSource?): T? =
        suspendCancellableCoroutine { cont ->
            addOnSuccessListener { cont.resume(it) }
            addOnFailureListener { cont.resume(null) }
            addOnCanceledListener { cont.resume(null) }
            cont.invokeOnCancellation { cts?.cancel() }
        }
}
