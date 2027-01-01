package com.example.hooligan

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.hooligan.data.ThemeMode
import com.example.hooligan.ui.theme.HooliganTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val expenseViewModel: ExpenseViewModel = viewModel(
                factory = ExpenseViewModel.factory(applicationContext)
            )
            val uiState by expenseViewModel.uiState.collectAsStateWithLifecycle()

            val useDarkTheme = when (uiState.settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            HooliganTheme(darkTheme = useDarkTheme) {
                val currentExpenses = uiState.expenses
                val coroutineScope = rememberCoroutineScope()
                val dashboardSnackbarHostState = remember { SnackbarHostState() }
                val settingsSnackbarHostState = remember { SnackbarHostState() }

                val availableCategories = listOf(
                    getString(R.string.cat_food),
                    getString(R.string.cat_shopping),
                    getString(R.string.cat_drinks),
                    getString(R.string.cat_transport)
                )

                val backStack = rememberNavBackStack(NavKey.Dashboard)

                fun handleDelete(expenseToDelete: Expense, popBack: Boolean = false) {
                    expenseViewModel.deleteExpense(
                        expense = expenseToDelete,
                        onDeleted = {
                            if (popBack && backStack.size > 1) {
                                backStack.removeLastOrNull()
                            }
                            coroutineScope.launch {
                                dashboardSnackbarHostState.currentSnackbarData?.dismiss()
                                val result = dashboardSnackbarHostState.showSnackbar(
                                    message = getString(R.string.msg_expense_deleted),
                                    actionLabel = getString(R.string.action_undo),
                                    duration = SnackbarDuration.Short
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    expenseViewModel.restoreExpense(
                                        expense = expenseToDelete
                                    ) { restored ->
                                        if (!restored) {
                                            coroutineScope.launch {
                                                dashboardSnackbarHostState.showSnackbar(
                                                    message = getString(R.string.msg_action_failed),
                                                    duration = SnackbarDuration.Short
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        onError = {
                            coroutineScope.launch {
                                dashboardSnackbarHostState.showSnackbar(
                                    message = getString(R.string.msg_action_failed),
                                    duration = SnackbarDuration.Short
                                )
                            }
                        }
                    )
                }

                NavDisplay(
                    backStack = backStack,
                    onBack = {
                        if (backStack.size > 1) {
                            backStack.removeLastOrNull()
                        }
                    }
                ) { navKey ->
                    when (navKey) {
                        is NavKey.Dashboard -> {
                            ExpenseDashboard(
                                uiState = uiState,
                                categories = availableCategories,
                                onExpenseClick = { clickedExpense ->
                                    backStack.add(NavKey.Detail(clickedExpense.id))
                                },
                                onAddExpense = {
                                    backStack.add(NavKey.Form(null))
                                },
                                onDeleteExpense = { expenseToDelete ->
                                    handleDelete(expenseToDelete, popBack = false)
                                },
                                onOpenSettings = {
                                    backStack.add(NavKey.Settings)
                                },
                                onRetry = {
                                    expenseViewModel.refreshExpenses()
                                },
                                snackbarHostState = dashboardSnackbarHostState
                            )
                        }

                        is NavKey.Settings -> {
                            SettingsScreen(
                                settings = uiState.settings,
                                isExporting = uiState.isExporting,
                                onBack = {
                                    backStack.removeLastOrNull()
                                },
                                onCurrencyChange = { currency ->
                                    expenseViewModel.setDefaultCurrency(currency)
                                },
                                onThemeChange = { themeMode ->
                                    expenseViewModel.setThemeMode(themeMode)
                                },
                                onMonthlyBudgetChange = { budgetUsd ->
                                    expenseViewModel.setMonthlyBudgetUsd(budgetUsd)
                                },
                                onExportClick = {
                                    expenseViewModel.exportExpenses { result ->
                                        coroutineScope.launch {
                                            settingsSnackbarHostState.currentSnackbarData?.dismiss()
                                            result.fold(
                                                onSuccess = { exportResult ->
                                                    settingsSnackbarHostState.showSnackbar(
                                                        message = getString(
                                                            R.string.msg_export_success,
                                                            exportResult.exportedCount,
                                                            exportResult.downloadsLocation
                                                        ),
                                                        duration = SnackbarDuration.Long
                                                    )
                                                },
                                                onFailure = {
                                                    settingsSnackbarHostState.showSnackbar(
                                                        message = getString(R.string.msg_export_failed),
                                                        duration = SnackbarDuration.Short
                                                    )
                                                }
                                            )
                                        }
                                    }
                                },
                                snackbarHostState = settingsSnackbarHostState
                            )
                        }

                        is NavKey.Detail -> {
                            ExpenseDetailScreen(
                                expenseId = navKey.expenseId,
                                expenses = currentExpenses,
                                onBack = {
                                    backStack.removeLastOrNull()
                                },
                                onEdit = { expenseToEdit ->
                                    backStack.add(NavKey.Form(expenseToEdit.id))
                                },
                                onDelete = { expenseToDelete ->
                                    handleDelete(expenseToDelete, popBack = true)
                                },
                                snackbarHostState = dashboardSnackbarHostState
                            )
                        }

                        is NavKey.Form -> {
                            val isEdit = navKey.expenseId != null
                            ExpenseFormScreen(
                                expenseId = navKey.expenseId,
                                expenses = currentExpenses,
                                categories = availableCategories,
                                defaultCurrency = uiState.settings.defaultCurrency,
                                onBack = {
                                    backStack.removeLastOrNull()
                                },
                                onSave = { savedExpense ->
                                    val onSaveComplete: (Boolean) -> Unit = { success ->
                                        if (success) {
                                            while (backStack.size > 1 && (backStack.last() is NavKey.Form || backStack.last() is NavKey.Detail)) {
                                                backStack.removeLastOrNull()
                                            }
                                            coroutineScope.launch {
                                                dashboardSnackbarHostState.showSnackbar(
                                                    message = getString(R.string.msg_expense_saved),
                                                    duration = SnackbarDuration.Short
                                                )
                                            }
                                        } else {
                                            coroutineScope.launch {
                                                dashboardSnackbarHostState.showSnackbar(
                                                    message = getString(R.string.msg_action_failed),
                                                    duration = SnackbarDuration.Short
                                                )
                                            }
                                        }
                                    }

                                    if (isEdit) {
                                        expenseViewModel.updateExpense(savedExpense, onSaveComplete)
                                    } else {
                                        expenseViewModel.addExpense(savedExpense, onSaveComplete)
                                    }
                                },
                                snackbarHostState = dashboardSnackbarHostState
                            )
                        }
                    }
                }
            }
        }
    }
}
