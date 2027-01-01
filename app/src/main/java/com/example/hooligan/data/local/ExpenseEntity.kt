package com.example.hooligan.data.local

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import com.example.hooligan.Expense
import java.time.LocalDate

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey
    val id: String,
    val amount: Double,
    val currency: String,
    val category: String,
    val date: String,
    val remark: String? = null
)

fun ExpenseEntity.toExpense(): Expense = Expense(
    id = id,
    amount = amount,
    currency = currency,
    category = category,
    date = LocalDate.parse(date),
    remark = remark
)

fun Expense.toEntity(): ExpenseEntity = ExpenseEntity(
    id = id,
    amount = amount,
    currency = currency,
    category = category,
    date = date.toString(),
    remark = remark
)
