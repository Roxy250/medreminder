package com.yourname.medreminder.ui.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.yourname.medreminder.ui.detail.MedicineDetailScreen
import com.yourname.medreminder.ui.edit.EditMedicineScreen
import com.yourname.medreminder.ui.medicines.MedicineListScreen
import com.yourname.medreminder.ui.setup.SetupScreen

object Routes {
    const val MEDICINES = "medicines"
    const val SETUP = "setup"
    const val ARG_ID = "id"
    const val EDIT = "edit?$ARG_ID={$ARG_ID}"

    const val DETAIL = "medicine/{$ARG_ID}"

    fun edit(id: Long = 0) = "edit?$ARG_ID=$id"
    fun detail(id: Long) = "medicine/$id"
}

@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Routes.MEDICINES) {
        composable(Routes.MEDICINES) { entry ->
            MedicineListScreen(
                // Ignore a second tap while the next screen is already opening.
                onAdd = dropUnlessResumed { navController.navigate(Routes.edit()) },
                onSetup = dropUnlessResumed { navController.navigate(Routes.SETUP) },
                onOpen = { id ->
                    if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Routes.detail(id))
                    }
                },
            )
        }
        composable(
            route = Routes.DETAIL,
            arguments = listOf(navArgument(Routes.ARG_ID) { type = NavType.LongType }),
        ) { entry ->
            val id = entry.arguments?.getLong(Routes.ARG_ID) ?: 0L
            MedicineDetailScreen(
                onBack = { navController.popBackStack() },
                onEdit = {
                    if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(Routes.edit(id))
                    }
                },
            )
        }
        composable(Routes.SETUP) {
            SetupScreen(onBack = { navController.popBackStack(Routes.MEDICINES, inclusive = false) })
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
