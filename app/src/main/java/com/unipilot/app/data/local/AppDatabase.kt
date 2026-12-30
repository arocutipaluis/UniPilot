package com.unipilot.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.unipilot.app.data.local.dao.AssessmentDao
import com.unipilot.app.data.local.dao.AttendanceLogDao
import com.unipilot.app.data.local.dao.BlockedNotificationDao
import com.unipilot.app.data.local.dao.ClassSessionDao
import com.unipilot.app.data.local.dao.CourseDao
import com.unipilot.app.data.local.dao.FocusSessionDao
import com.unipilot.app.data.local.dao.PlayerProfileDao
import com.unipilot.app.data.local.entity.AssessmentEntity
import com.unipilot.app.data.local.entity.AttendanceLogEntity
import com.unipilot.app.data.local.entity.BlockedNotificationEntity
import com.unipilot.app.data.local.entity.ClassSessionEntity
import com.unipilot.app.data.local.entity.CourseEntity
import com.unipilot.app.data.local.entity.FocusSessionEntity
import com.unipilot.app.data.local.entity.PlayerProfileEntity

@Database(
    entities = [
        CourseEntity::class,
        ClassSessionEntity::class,
        AssessmentEntity::class,
        AttendanceLogEntity::class,
        FocusSessionEntity::class,
        BlockedNotificationEntity::class,
        PlayerProfileEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(UniPilotTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun courseDao(): CourseDao
    abstract fun classSessionDao(): ClassSessionDao
    abstract fun assessmentDao(): AssessmentDao
    abstract fun attendanceLogDao(): AttendanceLogDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun blockedNotificationDao(): BlockedNotificationDao
    abstract fun playerProfileDao(): PlayerProfileDao

    companion object {
        private const val DATABASE_NAME = "unipilot.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                ).build().also { INSTANCE = it }
            }
        }
    }
}
