package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GalleryDao {
    // Favorites
    @Query("SELECT mediaKey FROM favorites")
    fun observeFavoriteKeys(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE mediaKey = :mediaKey")
    suspend fun removeFavorite(mediaKey: String)

    // Custom albums
    @Query("SELECT * FROM custom_albums ORDER BY createdAtMs DESC")
    fun observeCustomAlbums(): Flow<List<CustomAlbumEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAlbum(album: CustomAlbumEntity): Long

    @Query("UPDATE custom_albums SET name = :newName WHERE id = :albumId")
    suspend fun renameAlbum(albumId: Long, newName: String)

    @Query("DELETE FROM custom_albums WHERE id = :albumId")
    suspend fun deleteAlbum(albumId: Long)

    @Query("DELETE FROM album_media WHERE albumId = :albumId")
    suspend fun clearAlbumMedia(albumId: Long)

    // Album media cross-refs
    @Query("SELECT * FROM album_media")
    fun observeAllAlbumMedia(): Flow<List<AlbumMediaCrossRef>>

    @Query("SELECT mediaKey FROM album_media WHERE albumId = :albumId ORDER BY addedAtMs DESC")
    fun observeMediaKeysInAlbum(albumId: Long): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addMediaToAlbum(ref: AlbumMediaCrossRef)

    @Query("DELETE FROM album_media WHERE albumId = :albumId AND mediaKey = :mediaKey")
    suspend fun removeMediaFromAlbum(albumId: Long, mediaKey: String)

    @Query("DELETE FROM album_media WHERE mediaKey = :mediaKey")
    suspend fun removeMediaFromAllAlbums(mediaKey: String)

    // Private vault
    @Query("SELECT * FROM private_vault WHERE isTrashed = 0 ORDER BY hiddenAtMs DESC")
    fun observeVaultItems(): Flow<List<VaultItemEntity>>

    @Query("SELECT * FROM private_vault WHERE isTrashed = 1 ORDER BY trashedAtMs DESC")
    fun observeTrashedVaultItems(): Flow<List<VaultItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVaultItem(item: VaultItemEntity): Long

    @Query("UPDATE private_vault SET displayName = :newName WHERE id = :id")
    suspend fun renameVaultItem(id: Long, newName: String)

    @Query("UPDATE private_vault SET isTrashed = :trashed, trashedAtMs = :trashedAt WHERE id = :id")
    suspend fun setVaultItemTrashed(id: Long, trashed: Boolean, trashedAt: Long)

    @Query("DELETE FROM private_vault WHERE id = :id")
    suspend fun deleteVaultItem(id: Long)

    @Query("SELECT * FROM private_vault WHERE id = :id LIMIT 1")
    suspend fun getVaultItemById(id: Long): VaultItemEntity?
}
