package com.noviahome.iotmqtt.data

import androidx.room.*

@Entity(tableName = "tiles")
data class Tile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val subTopic: String,
    val jsonPath: String,
    val publishEnabled: Boolean = true,
    val pubTopic: String,
    val payloadOn: String,
    val payloadOff: String,
    val qos: Int = 0,
    val retained: Boolean = false,
    val isOn: Boolean = false
)

@Dao interface TileDao {
    @Query("SELECT * FROM tiles ORDER BY id") fun observeAll(): kotlinx.coroutines.flow.Flow<List<Tile>>
    @Insert suspend fun insert(tile: Tile)
    @Update suspend fun update(tile: Tile)
    @Delete suspend fun delete(tile: Tile)
    @Query("SELECT COUNT(*) FROM tiles") suspend fun count(): Int
}

@Database(entities = [Tile::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() { abstract fun tileDao(): TileDao }
