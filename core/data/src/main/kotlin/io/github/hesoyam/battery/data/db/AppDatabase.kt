package io.github.hesoyam.battery.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [SessionEntity::class, SampleEntity::class, CapacityEstimateEntity::class, ChargerProfileEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sessions(): SessionDao
    abstract fun samples(): SampleDao
    abstract fun capacity(): CapacityDao
    abstract fun chargers(): ChargerDao

    companion object {
        const val NAME = "battery-history.db"
    }
}
