package pt.ceu.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import pt.ceu.app.ui.locations.LocationsScreen
import pt.ceu.app.ui.main.MainScreen
import pt.ceu.app.ui.map.MapScreen
import pt.ceu.app.ui.settings.SettingsScreen

object Routes {
    const val MAIN = "main"
    const val ARG_ADD = "add"
    const val LOCATIONS = "locations?$ARG_ADD={$ARG_ADD}"
    const val SETTINGS = "settings"
    const val ARG_LOCATION_ID = "locationId"
    const val MAP = "map/{$ARG_LOCATION_ID}"

    /** -1 = no location (the screen uses the first one). */
    fun map(locationId: Long?) = "map/${locationId ?: -1}"

    /** [add] opens the screen ready to search for a new place. */
    fun locations(add: Boolean = false) = "locations?$ARG_ADD=$add"
}

@Composable
fun CeuNavHost(navController: NavHostController = rememberNavController()) {
    val locationArg = listOf(navArgument(Routes.ARG_LOCATION_ID) { type = NavType.LongType })

    NavHost(navController = navController, startDestination = Routes.MAIN) {
        composable(Routes.MAIN) {
            MainScreen(
                onOpenLocations = { navController.navigate(Routes.locations()) },
                onAddLocation = { navController.navigate(Routes.locations(add = true)) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenMap = { navController.navigate(Routes.map(it)) },
            )
        }
        composable(
            Routes.LOCATIONS,
            arguments = listOf(navArgument(Routes.ARG_ADD) { type = NavType.BoolType; defaultValue = false }),
        ) { entry ->
            LocationsScreen(
                startWithSearch = entry.arguments?.getBoolean(Routes.ARG_ADD) == true,
                onBack = { navController.popBackStack() },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.MAP, arguments = locationArg) {
            MapScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
