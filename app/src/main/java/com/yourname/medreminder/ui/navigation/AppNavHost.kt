package com.yourname.medreminder.ui.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.yourname.medreminder.ui.edit.EditMedicineScreen
import com.yourname.medreminder.ui.medicines.MedicineListScreen

object Routes {
    const val MEDICINES = "medicines"
    const val ARG_ID = "id"
    const val EDIT = "edit?$ARG_ID={$ARG_ID}"

    fun edit(id: Long = 0) = "edit?$ARG_ID=$id"
}

@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Routes.MEDICINES) {
        composable(Routes.MEDICINES) { entry ->
            MedicineListScreen(
                // Ignore a second tap while the next screen is already opening.
                onAdd = dropUnlessResumed { navController.navigate(Routes.edit()) },
                onOpen = { id ->
                    if (entry.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                        navController.navigate(Routes.edit(id))
                    }
                },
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
            EditMedicineScreen(onDone = { navController.popBackStack(Routes.MEDICINES, inclusive = false) })
        }
    }
}
