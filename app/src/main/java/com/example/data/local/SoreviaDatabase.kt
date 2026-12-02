package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SongEntity::class,
        PlaylistEntity::class,
        PlaylistSongCrossRef::class,
        FavoriteEntity::class,
        ListeningHistoryEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class SoreviaDatabase : RoomDatabase() {
    abstract fun soreviaDao(): SoreviaDao

    companion object {
        @Volatile
        private var INSTANCE: SoreviaDatabase? = null

        fun getInstance(context: Context): SoreviaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SoreviaDatabase::class.java,
                    "sorevia_music.db"
                ).fallbackToDestructiveMigration(true).build().also { INSTANCE = it }
            }
        }
    }
}
