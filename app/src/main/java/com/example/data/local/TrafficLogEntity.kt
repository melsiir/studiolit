// Room entity storing each intercepted, cached, compressed, or blocked web request.
package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "traffic_logs",
    indices = [Index(value = ["timestamp"])],
)
data class TrafficLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
    val url: String,
    val host: String,
    val path: String,
    val resourceType: String,
    val action: String,
    val category: String,
    val statusCode: Int,
    val originalBytes: Long,
    val transferredBytes: Long,
    val savedBytes: Long,
    val durationMs: Int,
    val isEstimated: Boolean = false,
    val pageSection: String = "Studio Home",
)
