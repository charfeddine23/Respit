package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface PermanenceDao {
    @Query("SELECT * FROM permanence_assignments WHERE yearMonth = :yearMonth ORDER BY dayOfMonth ASC")
    fun getAssignmentsForMonth(yearMonth: String): Flow<List<PermanenceAssignment>>

    @Query("SELECT * FROM permanence_assignments ORDER BY dateMillis ASC")
    fun getAllAssignments(): Flow<List<PermanenceAssignment>>

    @Query("SELECT * FROM permanence_assignments WHERE yearMonth = :yearMonth ORDER BY dayOfMonth ASC")
    suspend fun getAssignmentsForMonthOnce(yearMonth: String): List<PermanenceAssignment>

    @Query("SELECT * FROM permanence_assignments ORDER BY dateMillis ASC")
    suspend fun getAllAssignmentsOnce(): List<PermanenceAssignment>

    @Query("SELECT * FROM permanence_assignments WHERE dateMillis BETWEEN :startMillis AND :endMillis ORDER BY dateMillis ASC")
    suspend fun getAssignmentsBetween(startMillis: Long, endMillis: Long): List<PermanenceAssignment>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(assignments: List<PermanenceAssignment>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(assignment: PermanenceAssignment)

    @Query("DELETE FROM permanence_assignments WHERE yearMonth = :yearMonth")
    suspend fun deleteAllForMonth(yearMonth: String)

    @Query("DELETE FROM permanence_assignments WHERE yearMonth = :yearMonth AND isLocked = 0")
    suspend fun deleteUnlockedForMonth(yearMonth: String)

    @Query("DELETE FROM permanence_assignments")
    suspend fun clearAll()

    @Query("UPDATE permanence_assignments SET isLocked = 1, updatedAtMillis = :now WHERE yearMonth < :currentYearMonth AND isLocked = 0")
    suspend fun sealPastMonths(currentYearMonth: String, now: Long = System.currentTimeMillis()): Int

    @Query("DELETE FROM permanence_assignments WHERE yearMonth < :startYearMonth")
    suspend fun deleteBeforeStartMonth(startYearMonth: String): Int

    @Transaction
    suspend fun replaceMonthAssignments(yearMonth: String, assignments: List<PermanenceAssignment>) {
        deleteAllForMonth(yearMonth)
        if (assignments.isNotEmpty()) {
            upsertAll(assignments)
        }
    }
}
