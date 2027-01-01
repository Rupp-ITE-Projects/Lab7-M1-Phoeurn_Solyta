package com.example.hooligan

import com.example.hooligan.data.ExpenseCsvExporter
import com.example.hooligan.data.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class Lab7LogicTest {

    @Test
    fun budgetLeft_sumsOnlyThisMonthAndConvertsKhrAt4000() {
        val today = LocalDate.now()
        val lastMonth = today.minusMonths(1)

        val state = ExpenseDashboardUiState(
            expenses = listOf(
                Expense("1", 25.0, "USD", "Food", today, "Lunch"),
                Expense("2", 40_000.0, "KHR", "Drinks", today, "Coffee"), // 10 USD
                Expense("3", 500.0, "USD", "Shopping", lastMonth, "Last month item")
            ),
            settings = UserSettings(defaultCurrency = "USD", monthlyBudgetUsd = 100.0)
        )

        assertEquals(35.0, state.thisMonthTotalUsd, 0.001)
        assertEquals(65.0, state.budgetLeftUsd, 0.001)
        assertFalse(state.isOverBudget)
    }

    @Test
    fun budgetLeft_detectsOverBudgetWhenTotalExceedsBudget() {
        val today = LocalDate.now()
        val state = ExpenseDashboardUiState(
            expenses = listOf(
                Expense("1", 60.0, "USD", "Food", today, null),
                Expense("2", 20_000.0, "KHR", "Transport", today, null) // 5 USD
            ),
            settings = UserSettings(defaultCurrency = "KHR", monthlyBudgetUsd = 50.0)
        )

        assertEquals(65.0, state.thisMonthTotalUsd, 0.001)
        assertEquals(-15.0, state.budgetLeftUsd, 0.001)
        assertTrue(state.isOverBudget)
        assertEquals("-60,000 KHR", formatCurrencyFromUsd(state.budgetLeftUsd, "KHR"))
        assertEquals("-$15.00", formatCurrencyFromUsd(state.budgetLeftUsd, "USD"))
    }

    @Test
    fun csvExporter_formatsHeaderColumnsAndEscapesSpecialChars() {
        val expenses = listOf(
            Expense("1", 12.5, "USD", "Food", LocalDate.of(2026, 4, 15), "Coffee, tea & \"cake\""),
            Expense("2", 8000.0, "KHR", "Transport", LocalDate.of(2026, 4, 16), null)
        )

        val lines = ExpenseCsvExporter.buildCsv(expenses).trimEnd().lines()
        assertEquals(3, lines.size)
        assertEquals("date,category,amount,currency,remark", lines[0])
        assertEquals("2026-04-15,Food,12.50,USD,\"Coffee, tea & \"\"cake\"\"\"", lines[1])
        assertEquals("2026-04-16,Transport,8000,KHR,", lines[2])
    }
}
