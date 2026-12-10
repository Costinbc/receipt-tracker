package com.example.receipttracker.ui.list

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.receipttracker.domain.model.BudgetStatus
import com.example.receipttracker.domain.model.Category
import com.example.receipttracker.domain.model.Expense
import com.example.receipttracker.domain.model.ExpenseSummaries
import com.example.receipttracker.domain.model.MoneyTotal
import com.example.receipttracker.ui.common.NotificationAccess
import com.example.receipttracker.ui.theme.ReceiptTrackerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

/**
 * The budget card's side of the notification permission: what the user sees when alerts are off,
 * and that the way back is there. The screen is stateless, so each access state is set directly.
 */
@RunWith(AndroidJUnit4::class)
class BudgetAlertsPermissionTest {

    @get:Rule
    val compose = createComposeRule()

    private var enableClicks = 0

    private fun show(access: NotificationAccess) {
        val today = LocalDate.now()
        val expenses = listOf(Expense(1, "Lidl", 90_00, "RON", today, Category.GROCERIES))
        val limit = MoneyTotal("RON", 100_00)
        compose.setContent {
            ReceiptTrackerTheme {
                ExpenseListScreen(
                    uiState = ExpenseListUiState(
                        expenses = expenses,
                        summary = ExpenseSummaries.forMonth(expenses, YearMonth.from(today)),
                        budgetLimit = limit,
                        budgetStatus = BudgetStatus(limit, MoneyTotal("RON", 90_00)),
                    ),
                    onExpenseClick = {},
                    onAddClick = {},
                    notifications = access,
                    onEnableAlerts = { enableClicks++ },
                )
            }
        }
    }

    @Test
    fun allowed_showsNoPermissionNotice() {
        show(NotificationAccess.ALLOWED)

        compose.onNodeWithText("90% of", substring = true).assertExists()
        compose.onNodeWithText("Notifications are off", substring = true).assertDoesNotExist()
    }

    @Test
    fun notYetAllowed_offersToAskAgain() {
        show(NotificationAccess.CAN_ASK)

        compose.onNodeWithText("Notifications are off", substring = true).assertExists()
        compose.onNodeWithText("Turn on alerts").performClick()

        assertEquals(1, enableClicks)
    }

    @Test
    fun refusedForGood_sendsTheUserToSettings() {
        show(NotificationAccess.BLOCKED)

        compose.onNodeWithText("Turn on alerts").assertDoesNotExist()
        compose.onNodeWithText("Open settings").performClick()

        assertEquals(1, enableClicks)
    }
}
