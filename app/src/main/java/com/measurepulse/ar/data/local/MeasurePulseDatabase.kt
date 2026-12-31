package com.measurepulse.ar.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase

class Converters {
    @TypeConverter fun fromCategory(c: ScanCategory): String = c.name
    @TypeConverter fun toCategory(s: String): ScanCategory = ScanCategory.valueOf(s)
}

/** Version 1.0.0 stored its example projects like real scans: recognise them by their fixed titles. */
class MarkSamples : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        for (title in SampleScans.titles) {
            db.execSQL("UPDATE room_scans SET isSample = 1, qualityLabel = ? WHERE title = ?", arrayOf<Any>(SampleScans.QUALITY, title))
        }
    }
}

@Database(
    entities = [RoomScanEntity::class],
    version = 4,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2), // v2: polygonJson
        AutoMigration(from = 2, to = 3), // v3: openingsJson
        AutoMigration(from = 3, to = 4, spec = MarkSamples::class), // v4: isSample
    ],
)
@TypeConverters(Converters::class)
abstract class MeasurePulseDatabase : RoomDatabase() {
    abstract fun roomScanDao(): RoomScanDao

    companion object {
        const val NAME = "measurepulse.db"
    }
}
