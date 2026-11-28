package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "permanence_assignments",
    indices = [
        Index(value = ["yearMonth", "dayOfMonth"], unique = true),
        Index(value = ["dateMillis"])
    ]
)
data class PermanenceAssignment(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val yearMonth: String,
    val dayOfMonth: Int,
    val dateMillis: Long,
    val dayOfWeek: Int,
    val isWeekendDay: Boolean,
    val weekendGroupId: String = "",
    val personnelId: Long,
    val isLocked: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)
