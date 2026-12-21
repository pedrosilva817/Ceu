package pt.ceu.app.ui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pt.ceu.app.domain.model.WeatherCondition
import pt.ceu.app.ui.components.WeatherIcon
import pt.ceu.app.ui.theme.CeuTheme

/** Every weather icon at strip size, with its name. Only run with -Pscreenshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class IconScreenshots {

    @get:Rule
    val rule = createComposeRule()

    @Before
    fun onlyOnRequest() {
        assumeTrue(System.getProperty("ceu.screenshots") == "true")
    }

    @Test
    fun icons() {
        rule.setContent {
            CeuTheme {
                Column(Modifier.background(Color(0xFF1C2029)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    WeatherCondition.entries.forEach { c ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            WeatherIcon(c, isDay = true, size = 40.dp)
                            WeatherIcon(c, isDay = true, size = 40.dp)
                            Text(c.label, color = Color.White, fontSize = 18.sp)
                        }
                    }
                }
            }
        }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/icons.png")
    }
}
