package pt.ceu.app.widget

import pt.ceu.app.domain.i18n.tr
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import pt.ceu.app.MainActivity
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.domain.provider.ProviderRegistry
import pt.ceu.app.domain.repository.ForecastRepository
import pt.ceu.app.domain.repository.LocationRepository
import pt.ceu.app.domain.repository.SettingsRepository
import pt.ceu.app.domain.repository.WidgetUpdater
import pt.ceu.app.ui.common.SkyKind
import pt.ceu.app.ui.common.UnitFormatter
import pt.ceu.app.ui.common.skyKindOf
import pt.ceu.app.ui.components.drawWeatherIcon
import pt.ceu.app.ui.components.skyColors

/** Home screen widget: first location, current temperature and condition (cached data). */
class CeuWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = loadData(context)
        provideContent { WidgetContent(data) }
    }

    private data class WidgetData(
        val name: String,
        val temperature: String,
        val condition: WeatherCondition,
        val isDay: Boolean,
        val highLow: String?,
        val sky: SkyKind,
    )

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WidgetEntryPoint {
        fun locations(): LocationRepository
        fun forecasts(): ForecastRepository
        fun settings(): SettingsRepository
        fun registry(): ProviderRegistry
    }

    private suspend fun loadData(context: Context): WidgetData? {
        val ep = EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)
        val location = ep.locations().locations.first().firstOrNull() ?: return null
        val prefs = ep.settings().preferences.first()
        val model = ep.registry().model(prefs.defaultSource, prefs.defaultModelId)
        val forecast = ep.forecasts().observeCached(location, model).first() ?: return null
        val fmt = UnitFormatter(prefs.temperatureUnit, prefs.windSpeedUnit)
        val today = Instant.now().atZone(forecast.timeZone).toLocalDate()
        val day = forecast.daily.firstOrNull { it.date == today }
        val cur = forecast.current
        return WidgetData(
            name = location.name,
            temperature = fmt.temp(cur.temperatureC),
            condition = cur.condition,
            isDay = cur.isDay,
            highLow = day?.let { tr("Máx.: ${fmt.temp(it.maxC)} Mín.: ${fmt.temp(it.minC)}", "H: ${fmt.temp(it.maxC)} L: ${fmt.temp(it.minC)}") },
            sky = skyKindOf(cur.condition, cur.isDay),
        )
    }

    @Composable
    private fun WidgetContent(data: WidgetData?) {
        val white = ColorProvider(Color.White)
        val background = skyColors(data?.sky ?: SkyKind.CLOUDY_NIGHT)[1]
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .cornerRadius(20.dp)
                .background(background)
                .padding(12.dp)
                .clickable(actionStartActivity<MainActivity>()),
        ) {
            if (data == null) {
                Text("Céu", style = TextStyle(color = white, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                Text(tr("Abra a app para carregar a previsão.", "Open the app to load the forecast."), style = TextStyle(color = white, fontSize = 12.sp))
            } else {
                Text(data.name, maxLines = 1, style = TextStyle(color = white, fontSize = 14.sp, fontWeight = FontWeight.Bold))
            Text(data.temperature, style = TextStyle(color = white, fontSize = 40.sp))
            Spacer(GlanceModifier.defaultWeight())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    provider = ImageProvider(iconBitmap(data.condition, data.isDay)),
                    contentDescription = null,
                    modifier = GlanceModifier.size(22.dp),
                )
                Spacer(GlanceModifier.size(4.dp))
                Text(
                    data.condition.label,
                    maxLines = 1,
                    style = TextStyle(color = white, fontSize = 12.sp),
                    modifier = GlanceModifier.semantics { contentDescription = tr("Condição: ${data.condition.label}", "Condition: ${data.condition.label}") },
                )
            }
            data.highLow?.let { Text(it, maxLines = 1, style = TextStyle(color = white, fontSize = 12.sp)) }
            }
        }
    }

    /** Reuses the app's icons (drawn in a DrawScope) as a bitmap. */
    private fun iconBitmap(condition: WeatherCondition, isDay: Boolean, px: Int = 96): Bitmap {
        val image = ImageBitmap(px, px)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(px.toFloat(), px.toFloat())) {
            drawWeatherIcon(condition, isDay)
        }
        return image.asAndroidBitmap()
    }
}

class CeuWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CeuWidget()
}

@Singleton
class GlanceWidgetUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
) : WidgetUpdater {
    override suspend fun update() {
        runCatching { CeuWidget().updateAll(context) }
    }
}
