package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SynthKitEntity::class,
        MosaicPresetEntity::class,
        VoxelSceneEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class PixelDeckDatabase : RoomDatabase() {
    abstract fun studioDao(): StudioDao

    companion object {
        @Volatile
        private var INSTANCE: PixelDeckDatabase? = null

        fun getInstance(context: Context): PixelDeckDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PixelDeckDatabase::class.java,
                    "pixeldeck_studio.db"
                ).build().also { INSTANCE = it }
            }
    }
}
