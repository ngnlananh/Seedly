package com.seedly.app.data.local.entity

import androidx.room.Entity

/**
 * Một phiên bản lịch của thói quen: từ ngày [effectiveFrom] (epoch day) thói quen làm vào các thứ [weekdays].
 * Ví dụ "1,3,5" là thứ Hai, Tư, Sáu. Đổi lịch thì thêm dòng mới, không sửa dòng cũ.
 */
@Entity(tableName = "habit_schedules", primaryKeys = ["habitId", "effectiveFrom"])
data class HabitScheduleEntity(
    val habitId: String,
    val effectiveFrom: Long,
    val weekdays: String,
    val updatedAt: Long = 0L
)
