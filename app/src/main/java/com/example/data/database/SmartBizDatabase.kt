package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [UserEntity::class, DocumentEntity::class], version = 2, exportSchema = false)
abstract class SmartBizDatabase : RoomDatabase() {
    abstract fun smartBizDao(): SmartBizDao

    companion object {
        @Volatile
        private var INSTANCE: SmartBizDatabase? = null

        fun getDatabase(context: Context): SmartBizDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    SmartBizDatabase::class.java,
                    "smart_biz_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
