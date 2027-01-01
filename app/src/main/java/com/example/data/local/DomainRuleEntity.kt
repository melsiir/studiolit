// Room entity storing user-defined allow or block rules per domain.
package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "domain_rules")
data class DomainRuleEntity(
    @PrimaryKey val domain: String,
    val ruleType: String,
    val createdAt: Long = System.currentTimeMillis(),
)
