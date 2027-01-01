// Defines reactive Room DAO queries for traffic logs, aggregate byte savings, and domain rules.
package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class TrafficAggregate(
    val totalRequests: Int = 0,
    val compressedCount: Int = 0,
    val cachedCount: Int = 0,
    val blockedCount: Int = 0,
    val totalOriginalBytes: Long = 0L,
    val totalTransferredBytes: Long = 0L,
    val totalSavedBytes: Long = 0L,
    val avgDurationMs: Double = 0.0,
)

@Dao
interface StudioLiteDao {
    @Query("SELECT * FROM traffic_logs ORDER BY timestamp DESC LIMIT 500")
    fun observeRecentLogs(): Flow<List<TrafficLogEntity>>

    @Query(
        """
        SELECT 
            COUNT(*) AS totalRequests,
            SUM(CASE WHEN action = 'COMPRESSED' THEN 1 ELSE 0 END) AS compressedCount,
            SUM(CASE WHEN action = 'CACHED' THEN 1 ELSE 0 END) AS cachedCount,
            SUM(CASE WHEN action = 'BLOCKED' THEN 1 ELSE 0 END) AS blockedCount,
            COALESCE(SUM(originalBytes), 0) AS totalOriginalBytes,
            COALESCE(SUM(transferredBytes), 0) AS totalTransferredBytes,
            COALESCE(SUM(savedBytes), 0) AS totalSavedBytes,
            COALESCE(AVG(durationMs), 0) AS avgDurationMs
        FROM traffic_logs
        """
    )
    fun observeAggregate(): Flow<TrafficAggregate>

    @Insert
    suspend fun insertLog(log: TrafficLogEntity)

    @Insert
    suspend fun insertLogs(logs: List<TrafficLogEntity>)

    @Query("DELETE FROM traffic_logs WHERE id NOT IN (SELECT id FROM traffic_logs ORDER BY timestamp DESC LIMIT 500)")
    suspend fun trimLogs()

    @Query("DELETE FROM traffic_logs")
    suspend fun clearAllLogs()

    @Query("SELECT * FROM domain_rules ORDER BY createdAt DESC")
    fun observeDomainRules(): Flow<List<DomainRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: DomainRuleEntity)

    @Query("DELETE FROM domain_rules WHERE domain = :domain")
    suspend fun deleteRule(domain: String)
}
