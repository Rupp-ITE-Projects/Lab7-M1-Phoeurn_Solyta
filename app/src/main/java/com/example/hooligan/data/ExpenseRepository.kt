package com.example.hooligan.data

import com.example.hooligan.Expense
import com.example.hooligan.data.local.ExpenseDao
import com.example.hooligan.data.local.toEntity
import com.example.hooligan.data.local.toExpense
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ExpenseRepository(
    private val expenseDao: ExpenseDao,
    private val apiService: ExpenseApiService = ExpenseApi.service
) {
    val expenses: Flow<List<Expense>> = expenseDao.observeAll().map { entities ->
        entities.map { it.toExpense() }
    }

    suspend fun getAllExpensesOnce(): List<Expense> {
        return expenseDao.getAllOnce().map { it.toExpense() }
    }

    suspend fun refreshExpenses() {
        val remoteExpenses = apiService.getExpenses().map { it.toExpense() }
        expenseDao.replaceAll(remoteExpenses.map { it.toEntity() })
    }

    suspend fun addExpense(expense: Expense): Expense {
        val created = apiService.createExpense(expense.toDto()).toExpense()
        expenseDao.upsert(created.toEntity())
        return created
    }

    suspend fun updateExpense(expense: Expense): Expense {
        val updated = apiService.updateExpense(expense.id, expense.toDto()).toExpense()
        expenseDao.upsert(updated.toEntity())
        return updated
    }

    suspend fun deleteExpense(id: String) {
        apiService.deleteExpense(id)
        expenseDao.deleteById(id)
    }
}
