package com.hanage.alarm.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Alarm::class, CustomSound::class], version = 2, exportSchema = false)
abstract class AlarmDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmDao
    abstract fun customSoundDao(): CustomSoundDao

    companion object {
        @Volatile private var INSTANCE: AlarmDatabase? = null

        /**
         * v1 → v2:
         *  - dismissMode(TEXT: MATH/SHAKE/BOTH) を dismissMethods(INTEGER ビットマスク) に変換
         *  - mathTypes 列を追加（既存アラームは従来どおり「1桁＋1桁」のみ）
         * SQLite は古い端末で DROP COLUMN が使えないため、テーブルを作り直して移行する。
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE alarms_new (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "hour INTEGER NOT NULL, " +
                        "minute INTEGER NOT NULL, " +
                        "daysOfWeekMask INTEGER NOT NULL, " +
                        "enabled INTEGER NOT NULL, " +
                        "label TEXT NOT NULL, " +
                        "soundUri TEXT NOT NULL, " +
                        "dismissMethods INTEGER NOT NULL, " +
                        "mathTypes INTEGER NOT NULL, " +
                        "shakeThreshold INTEGER NOT NULL)"
                )
                db.execSQL(
                    "INSERT INTO alarms_new (id, hour, minute, daysOfWeekMask, enabled, label, soundUri, " +
                        "dismissMethods, mathTypes, shakeThreshold) " +
                        "SELECT id, hour, minute, daysOfWeekMask, enabled, label, soundUri, " +
                        "CASE dismissMode WHEN 'MATH' THEN 1 WHEN 'SHAKE' THEN 2 WHEN 'BOTH' THEN 3 ELSE 1 END, " +
                        "1, shakeThreshold FROM alarms"
                )
                db.execSQL("DROP TABLE alarms")
                db.execSQL("ALTER TABLE alarms_new RENAME TO alarms")
            }
        }

        fun getInstance(context: Context): AlarmDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AlarmDatabase::class.java,
                    "hanage_alarm.db"
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
    }
}
