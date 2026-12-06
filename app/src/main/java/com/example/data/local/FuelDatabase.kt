package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BranchEntity::class,
        MeterReadingEntity::class,
        WorkerEntity::class,
        OpenShiftEntity::class,
        ClosedShiftEntity::class,
        CustomerEntity::class,
        CustomerTransactionEntity::class,
        ExpenseEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class FuelDatabase : RoomDatabase() {
    abstract fun fuelDao(): FuelDao

    companion object {
        @Volatile
        private var INSTANCE: FuelDatabase? = null

        fun getInstance(context: Context): FuelDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FuelDatabase::class.java,
                    "fuel_station_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
