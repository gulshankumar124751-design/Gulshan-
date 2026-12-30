package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Room
import androidx.room.RoomDatabase

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val mediaKey: String,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_albums")
data class CustomAlbumEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "album_media",
    primaryKeys = ["albumId", "mediaKey"],
    indices = [Index("albumId"), Index("mediaKey")]
)
data class AlbumMediaCrossRef(
    val albumId: Long,
    val mediaKey: String,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "private_vault")
data class VaultItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val displayName: String,
    val storedFileName: String,
    val originalBucketName: String,
    val originalRelativePath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val isVideo: Boolean,
    val dateTakenMs: Long,
    val hiddenAtMs: Long = System.currentTimeMillis(),
    val isTrashed: Boolean = false,
    val trashedAtMs: Long = 0L
)

@Database(
    entities = [
        FavoriteEntity::class,
        CustomAlbumEntity::class,
        AlbumMediaCrossRef::class,
        VaultItemEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class GalleryDatabase : RoomDatabase() {
    abstract fun galleryDao(): GalleryDao

    companion object {
        @Volatile
        private var INSTANCE: GalleryDatabase? = null

        fun getInstance(context: Context): GalleryDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GalleryDatabase::class.java,
                    "my_gallery.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}
