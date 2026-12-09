package com.example.receipttracker.ui

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.receipttracker.ui.add.AddExpenseRoute
import com.example.receipttracker.ui.detail.ExpenseDetailRoute
import com.example.receipttracker.ui.list.ExpenseListRoute
import kotlinx.serialization.Serializable

@Serializable
object ExpenseListDestination

@Serializable
data class ExpenseDetailDestination(val id: Long)

@Serializable
object AddExpenseDestination

@Serializable
data class EditExpenseDestination(val id: Long)

/**
 * Navigation decides which screen is shown and how to get back, nothing else. It carries no
 * expense data: each screen asks its own ViewModel, which reads the repository.
 */
@Composable
fun AppNavigation() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = ExpenseListDestination) {
        composable<ExpenseListDestination> {
            ExpenseListRoute(
                onExpenseClick = { id -> navController.navigate(ExpenseDetailDestination(id)) },
                onAddClick = { navController.navigate(AddExpenseDestination) },
            )
        }
        composable<ExpenseDetailDestination> { backStackEntry ->
            val id = backStackEntry.toRoute<ExpenseDetailDestination>().id
            ExpenseDetailRoute(
                expenseId = id,
                onBack = { navController.popBackStack() },
                onEdit = { navController.navigate(EditExpenseDestination(id)) },
            )
        }
        composable<AddExpenseDestination> {
            AddExpenseRoute(
                onSaved = { navController.popBackStack() },
                onBack = { navController.popBackStack() },
            )
        }
        // The add form again, opened on an existing expense. Saving returns to its detail screen,
        // which observes the expense and so already shows the new values.
        composable<EditExpenseDestination> { backStackEntry ->
            AddExpenseRoute(
                onSaved = { navController.popBackStack() },
                onBack = { navController.popBackStack() },
                editingId = backStackEntry.toRoute<EditExpenseDestination>().id,
            )
        }
    }
}
