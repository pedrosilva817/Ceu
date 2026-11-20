package pt.ceu.app.data.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import pt.ceu.app.MainActivity
import pt.ceu.app.R
import pt.ceu.app.domain.model.Forecast
import pt.ceu.app.domain.model.SavedLocation
import pt.ceu.app.domain.util.RainAlertRules

/** Notificação "Chuva prevista" (opcional, ativada nas Definições). */
@Singleton
class RainAlertNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val prefs by lazy { context.getSharedPreferences("rain_alerts", Context.MODE_PRIVATE) }

    fun ensureChannel() {
        val channel = NotificationChannel(CHANNEL_ID, "Avisos de chuva", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Aviso quando se prevê chuva nas próximas horas"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /** Notifica no máximo uma vez por localização e hora prevista. */
    @SuppressLint("MissingPermission") // verificado em canNotify()
    fun notifyIfNeeded(location: SavedLocation, forecast: Forecast, now: Instant = Instant.now()) {
        if (!canNotify()) return
        val hour = RainAlertRules.upcomingRain(forecast, now) ?: return
        val key = "${location.id}:${hour.time.epochSecond}"
        if (prefs.getString(KEY_LAST, null) == key) return

        ensureChannel()
        val zone: ZoneId = forecast.timeZone
        val time = DateTimeFormatter.ofPattern("HH:mm").format(hour.time.atZone(zone))
        val chance = hour.precipitationProbability?.let { " ($it%)" }.orEmpty()
        val intent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_rain)
            .setContentTitle("Chuva prevista em ${location.name}")
            .setContentText("${hour.condition.label} por volta das $time$chance.")
            .setContentIntent(intent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        prefs.edit().putString(KEY_LAST, key).apply()
    }

    private companion object {
        const val CHANNEL_ID = "rain_alerts"
        const val NOTIFICATION_ID = 1001
        const val KEY_LAST = "last_alert"
    }
}
