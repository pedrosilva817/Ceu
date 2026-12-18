package pt.ceu.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import pt.ceu.app.ui.compare.ComparisonScreen
import pt.ceu.app.ui.locations.LocationsScreen
import pt.ceu.app.ui.main.MainScreen
import pt.ceu.app.ui.map.MapScreen
import pt.ceu.app.ui.settings.SettingsScreen

object Routes {
    const val MAIN = "main"
    const val LOCATIONS = "locations"
    const val SETTINGS = "settings"
    const val ARG_LOCATION_ID = "locationId"
    const val COMPARE = "compare/{$ARG_LOCATION_ID}"
    const val MAP = "map/{$ARG_LOCATION_ID}"

    /** -1 = no location (the screen uses the first one). */
    fun compare(locationId: Long?) = "compare/${locationId ?: -1}"
    fun map(locationId: Long?) = "map/${locationId ?: -1}"
}

@Composable
fun CeuNavHost(navController: NavHostController = rememberNavController()) {
    val locationArg = listOf(navArgument(Routes.ARG_LOCATION_ID) { type = NavType.LongType })

    NavHost(navController = navController, startDestination = Routes.MAIN) {
        composable(Routes.MAIN) {
            MainScreen(
                onOpenLocations = { navController.navigate(Routes.LOCATIONS) },
                onOpenMap = { navController.navigate(Routes.map(it)) },
                onOpenCompare = { navController.navigate(Routes.compare(it)) },
            )
        }
        composable(Routes.LOCATIONS) {
            LocationsScreen(
                onBack = { navController.popBackStack() },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.COMPARE, arguments = locationArg) {
            ComparisonScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.MAP, arguments = locationArg) {
            MapScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
