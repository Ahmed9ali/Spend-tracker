package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.ExpenseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY expenseDateEpochDay DESC, createdAtMillis DESC")
    fun observeAllExpenses(): Flow<List<ExpenseEntity>>

    @Query(
        "SELECT * FROM expenses WHERE expenseDateEpochDay BETWEEN :startEpochDay AND :endEpochDay " +
            "ORDER BY expenseDateEpochDay DESC, createdAtMillis DESC",
    )
    fun observeExpensesBetween(startEpochDay: Long, endEpochDay: Long): Flow<List<ExpenseEntity>>

    @Query(
        "SELECT * FROM expenses WHERE expenseDateEpochDay = :epochDay " +
            "ORDER BY createdAtMillis DESC",
    )
    fun observeExpensesForDay(epochDay: Long): Flow<List<ExpenseEntity>>

    @Query(
        "SELECT * FROM expenses WHERE expenseDateEpochDay BETWEEN :startEpochDay AND :endEpochDay " +
            "ORDER BY expenseDateEpochDay ASC, createdAtMillis ASC",
    )
    suspend fun getExpensesBetweenSync(startEpochDay: Long, endEpochDay: Long): List<ExpenseEntity>

    @Query("SELECT * FROM expenses ORDER BY expenseDateEpochDay ASC, createdAtMillis ASC")
    suspend fun getAllExpensesSync(): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenses(expenses: List<ExpenseEntity>): List<Long>

    @Update
    suspend fun updateExpense(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpenseById(id: Long)

    @Query("DELETE FROM expenses")
    suspend fun deleteAllExpenses()
}
