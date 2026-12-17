package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "expenses",
    indices = [
        Index(value = ["expenseDateEpochDay"]),
        Index(value = ["category"]),
    ],
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val itemName: String,
    val quantity: Double? = null,
    val unit: String? = null,
    val cost: Double,
    val category: ExpenseCategory,
    val rawTranscript: String? = null,
    val expenseDateEpochDay: Long,
    val createdAtMillis: Long = System.currentTimeMillis(),
)
