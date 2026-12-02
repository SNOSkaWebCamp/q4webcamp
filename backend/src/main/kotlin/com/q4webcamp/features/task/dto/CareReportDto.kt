package com.q4webcamp.features.task.dto

import com.q4webcamp.features.task.model.DailyTask
import com.q4webcamp.features.task.model.DailyTaskStatus
import com.q4webcamp.features.task.model.DailyTaskType
import kotlinx.serialization.Serializable

@Serializable
data class CareReportResponse(
    val petId: Int,
    val petName: String,
    val from: String,
    val to: String,
    val tasks: List<CareReportTaskResponse>
)

@Serializable
data class CareReportTaskResponse(
    val id: Int,
    val bookingId: Int,
    val date: String,
    val title: String,
    val type: DailyTaskType,
    val scheduledTime: String?,
    val status: DailyTaskStatus,
    val comment: String?,
    val completedAt: String?
)

fun DailyTask.toCareReportResponse() = CareReportTaskResponse(
    id = id,
    bookingId = bookingId,
    date = taskDate.toString(),
    title = title,
    type = type,
    scheduledTime = scheduledTime?.toString()?.take(5),
    status = status,
    comment = comment,
    completedAt = completedAt?.toString()
)
