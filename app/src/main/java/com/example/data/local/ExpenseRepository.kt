package com.example.data.local

import com.example.data.model.ExpenseEntity
import kotlinx.coroutines.flow.Flow

class ExpenseRepository(private val expenseDao: ExpenseDao) {

    fun observeAllExpenses(): Flow<List<ExpenseEntity>> = expenseDao.observeAllExpenses()

    fun observeExpensesBetween(startEpochDay: Long, endEpochDay: Long): Flow<List<ExpenseEntity>> =
        expenseDao.observeExpensesBetween(startEpochDay, endEpochDay)

    fun observeExpensesForDay(epochDay: Long): Flow<List<ExpenseEntity>> =
        expenseDao.observeExpensesForDay(epochDay)

    suspend fun getExpensesBetweenSync(startEpochDay: Long, endEpochDay: Long): List<ExpenseEntity> =
        expenseDao.getExpensesBetweenSync(startEpochDay, endEpochDay)

    suspend fun getAllExpensesSync(): List<ExpenseEntity> =
        expenseDao.getAllExpensesSync()

    suspend fun insertExpense(expense: ExpenseEntity): Long =
        expenseDao.insertExpense(expense)

    suspend fun insertExpenses(expenses: List<ExpenseEntity>): List<Long> =
        expenseDao.insertExpenses(expenses)

    suspend fun updateExpense(expense: ExpenseEntity) =
        expenseDao.updateExpense(expense)

    suspend fun deleteExpenseById(id: Long) =
        expenseDao.deleteExpenseById(id)

    suspend fun deleteAllExpenses() =
        expenseDao.deleteAllExpenses()
}
