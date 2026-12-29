package com.seedly.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Một giao dịch cộng XP. [id] cố định theo hoạt động nên mỗi hoạt động chỉ có một giao dịch hợp lệ.
 * [source] là HABIT, TASK hoặc DAILY_BONUS; [date] là ngày YYYY-MM-DD theo múi giờ người dùng;
 * [status] hiện luôn là VALID.
 */
@Entity(tableName = "xp_transactions")
data class XpTransactionEntity(
    @PrimaryKey val id: String,
    val source: String,
    val activityId: String,
    val amount: Int,
    val date: String,
    val createdAt: Long,
    val status: String
)
