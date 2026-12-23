package com.yourname.medreminder.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.yourname.medreminder.MedReminderApp
import com.yourname.medreminder.R
import com.yourname.medreminder.ui.detail.MedicineDetailScreen
import com.yourname.medreminder.ui.edit.EditMedicineScreen
import com.yourname.medreminder.ui.medicines.MedicineListScreen
import com.yourname.medreminder.ui.history.HistoryScreen
import com.yourname.medreminder.ui.more.MoreScreen
import com.yourname.medreminder.ui.setup.SetupScreen
import com.yourname.medreminder.ui.stock.StockScreen
import com.yourname.medreminder.ui.today.TodayScreen

object Routes {
    const val TODAY = "today"
    const val MEDICINES = "medicines"
    const val STOCK = "stock"
    const val MORE = "more"
    const val SETUP = "setup"
    const val HISTORY = "history"
    const val ARG_ID = "id"
    const val EDIT = "edit?$ARG_ID={$ARG_ID}"
    const val DETAIL = "medicine/{$ARG_ID}"

    fun edit(id: Long = 0) = "edit?$ARG_ID=$id"
    fun detail(id: Long) = "medicine/$id"
}

private data class Tab(val route: String, @StringRes val label: Int, @DrawableRes val icon: Int)

private val Tabs = listOf(
    Tab(Routes.TODAY, R.string.nav_today, R.drawable.ic_today),
    Tab(Routes.MEDICINES, R.string.nav_medicines, R.drawable.ic_pill),
    Tab(Routes.STOCK, R.string.nav_stock, R.drawable.ic_stock),
    Tab(Routes.MORE, R.string.nav_more, R.drawable.ic_more),
)

@Composable
fun AppNavHost() {
    val app = LocalContext.current.applicationContext as MedReminderApp
    val simple by app.prefs.simpleMode.collectAsStateWithLifecycle(initialValue = false)
    // Simple mode: larger text, and only the Today screen.
    val density = LocalDensity.current
    val scaled = if (simple) Density(density.density, density.fontScale * 1.25f) else density

    CompositionLocalProvider(LocalDensity provides scaled) {
        val navController = rememberNavController()
        val backStack by navController.currentBackStackEntryAsState()
        val destination = backStack?.destination
        val showBar = !simple && Tabs.any { tab -> destination?.route == tab.route }

        fun open(route: String, entry: androidx.navigation.NavBackStackEntry?) {
            // Ignore a second tap while the next screen is already opening.
            if (entry == null || entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                navController.navigate(route)
            }
        }

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showBar) {
                    NavigationBar {
                        Tabs.forEach { tab ->
                            NavigationBarItem(
                                selected = destination?.hierarchy?.any { it.route == tab.route } == true,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(Routes.TODAY) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                                label = { Text(stringResource(tab.label)) },
                            )
                        }
                    }
                }
            },
        ) { inner ->
            NavHost(
                navController = navController,
                startDestination = Routes.TODAY,
                modifier = Modifier.padding(inner).consumeWindowInsets(inner),
                enterTransition = { fadeIn(tween(120)) },
                exitTransition = { fadeOut(tween(80)) },
                popEnterTransition = { fadeIn(tween(120)) },
                popExitTransition = { fadeOut(tween(80)) },
            ) {
                composable(Routes.TODAY) { entry ->
                    TodayScreen(
                        onOpen = { id -> open(Routes.detail(id), entry) },
                        onMenu = if (simple) ({ open(Routes.MORE, entry) }) else null,
                    )
                }
                composable(Routes.MEDICINES) { entry ->
                    MedicineListScreen(
                        onAdd = { open(Routes.edit(), entry) },
                        onOpen = { id -> open(Routes.detail(id), entry) },
                    )
                }
                composable(Routes.STOCK) { entry ->
                    StockScreen(onOpen = { id -> open(Routes.detail(id), entry) })
                }
                composable(Routes.MORE) { entry ->
                    MoreScreen(
                        onBack = if (simple) ({ navController.popBackStack() }) else null,
                        onSetup = { open(Routes.SETUP, entry) },
                        onHistory = { open(Routes.HISTORY, entry) },
                    )
                }
                composable(Routes.SETUP) {
                    SetupScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.HISTORY) {
                    HistoryScreen(onBack = { navController.popBackStack() })
                }
                composable(
                    route = Routes.DETAIL,
                    arguments = listOf(navArgument(Routes.ARG_ID) { type = NavType.LongType }),
                ) { entry ->
                    val id = entry.arguments?.getLong(Routes.ARG_ID) ?: 0L
                    MedicineDetailScreen(
                        onBack = { navController.popBackStack() },
                        onEdit = { open(Routes.edit(id), entry) },
                    )
                }
                composable(
                    route = Routes.EDIT,
                    arguments = listOf(
                        navArgument(Routes.ARG_ID) {
                            type = NavType.LongType
                            defaultValue = 0L
                        },
                    ),
                ) {
                    EditMedicineScreen(onDone = { navController.popBackStack() })
                }
            }
        }
    }
}
