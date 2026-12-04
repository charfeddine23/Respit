package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.util.DateFormats

@Entity(
    tableName = "leave_records",
    indices = [
        Index(value = ["personnelId"]),
        Index(value = ["startDateMillis", "returnDateMillis"])
    ]
)
data class LeaveRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val personnelId: Long = 0,
    val personnelName: String,
    val personnelNameLatin: String = "",
    val rank: String,
    val registrationNumber: String,
    val leaveType: String,
    val startDateMillis: Long,
    val returnDateMillis: Long,
    val durationDays: Long,
    val statusText: String = "جارية",
    val destinationWilaya: String = "",
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
) {

    val formattedStartDate: String
        get() = DateFormats.formatIsoDateBidiSafe(startDateMillis)

    val formattedReturnDate: String
        get() = DateFormats.formatIsoDateBidiSafe(returnDateMillis)
}
