package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LeaveRecordDao {
    @Query("SELECT * FROM leave_records ORDER BY returnDateMillis DESC")
    fun getAllLeaves(): Flow<List<LeaveRecord>>

    @Query("SELECT * FROM leave_records ORDER BY id ASC")
    suspend fun getAllLeavesOnce(): List<LeaveRecord>

    @Query("SELECT * FROM leave_records WHERE personnelId = :personnelId ORDER BY returnDateMillis DESC")
    fun getLeavesForPersonnel(personnelId: Long): Flow<List<LeaveRecord>>

    @Query("SELECT COUNT(*) FROM leave_records")
    fun getLeavesCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM leave_records WHERE personnelId = :personnelId AND startDateMillis = :startMillis AND returnDateMillis = :returnMillis")
    suspend fun countExactLeave(personnelId: Long, startMillis: Long, returnMillis: Long): Int

    @Query("SELECT COUNT(*) FROM leave_records WHERE registrationNumber = :regNo AND startDateMillis = :startMillis AND returnDateMillis = :returnMillis")
    suspend fun countExactLeaveByReg(regNo: String, startMillis: Long, returnMillis: Long): Int

    @Query("UPDATE leave_records SET statusText = :statusText WHERE personnelId = :personnelId AND startDateMillis = :startMillis AND returnDateMillis = :returnMillis")
    suspend fun updateLeaveStatus(personnelId: Long, startMillis: Long, returnMillis: Long, statusText: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(leave: LeaveRecord): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(leaves: List<LeaveRecord>)

    @Query("SELECT * FROM leave_records WHERE (personnelId = :personnelId OR (registrationNumber = :regNo AND :regNo != '')) AND startDateMillis = :startMillis AND returnDateMillis = :returnMillis ORDER BY id DESC LIMIT 1")
    suspend fun findMatchingLeave(personnelId: Long, regNo: String, startMillis: Long, returnMillis: Long): LeaveRecord?

    @Update
    suspend fun update(leave: LeaveRecord)

    @Delete
    suspend fun delete(leave: LeaveRecord)

    @Query("DELETE FROM leave_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM leave_records")
    suspend fun clearAll()
}
