package com.unipilot.app.data.local

import androidx.room.TypeConverter
import com.unipilot.app.domain.model.AssessmentStatus
import com.unipilot.app.domain.model.AssessmentType
import com.unipilot.app.domain.model.AttendanceStatus
import com.unipilot.app.domain.model.PlayerRank

class UniPilotTypeConverters {

    @TypeConverter
    fun fromAssessmentType(value: AssessmentType): String = value.name

    @TypeConverter
    fun toAssessmentType(value: String): AssessmentType =
        AssessmentType.entries.firstOrNull { it.name == value } ?: AssessmentType.DELIVERABLE

    @TypeConverter
    fun fromAssessmentStatus(value: AssessmentStatus): String = value.name

    @TypeConverter
    fun toAssessmentStatus(value: String): AssessmentStatus =
        AssessmentStatus.entries.firstOrNull { it.name == value } ?: AssessmentStatus.PENDING

    @TypeConverter
    fun fromAttendanceStatus(value: AttendanceStatus): String = value.name

    @TypeConverter
    fun toAttendanceStatus(value: String): AttendanceStatus =
        AttendanceStatus.entries.firstOrNull { it.name == value } ?: AttendanceStatus.PRESENT

    @TypeConverter
    fun fromPlayerRank(value: PlayerRank): String = value.name

    @TypeConverter
    fun toPlayerRank(value: String): PlayerRank =
        PlayerRank.entries.firstOrNull { it.name == value } ?: PlayerRank.E
}
