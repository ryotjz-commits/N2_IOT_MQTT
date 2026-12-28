package com.noviahome.iotmqtt.data

import androidx.room.*
import androidx.room.migration.Migration
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "tiles",
    indices = [Index(value = ["accountId"])]
)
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
    val isOn: Boolean = false,
    // Every tile belongs to exactly one MQTT account. Existing rows migrate to "default".
    val accountId: String = DEFAULT_ACCOUNT_ID,
    // Universal dashboard component metadata. Defaults preserve legacy relay tiles.
    @ColumnInfo(defaultValue = "'SWITCH'") val widgetType: String = "SWITCH",
    @ColumnInfo(defaultValue = "'esp1'") val deviceId: String = "esp1",
    @ColumnInfo(defaultValue = "''") val unit: String = "",
    @ColumnInfo(defaultValue = "0") val minValue: Float = 0f,
    @ColumnInfo(defaultValue = "100") val maxValue: Float = 100f,
    // User-configurable visual and layout properties (Room migration 3 -> 4).
    @ColumnInfo(defaultValue = "'lightbulb'") val iconKey: String = "lightbulb",
    @ColumnInfo(defaultValue = "4280640491") val colorOn: Long = 0xFF2563EB,
    @ColumnInfo(defaultValue = "4284773515") val colorOff: Long = 0xFF64748B,
    @ColumnInfo(defaultValue = "1") val columnSpan: Int = 1,
    @ColumnInfo(defaultValue = "1") val rowSpan: Int = 1,
    @ColumnInfo(defaultValue = "0") val positionIndex: Int = 0,
    @ColumnInfo(defaultValue = "'EXACT'") val statusMatchMode: String = "EXACT"
)

const val DEFAULT_ACCOUNT_ID = "default"

@Dao
interface TileDao {
    @Query("SELECT * FROM tiles ORDER BY positionIndex, id")
    fun observeAll(): Flow<List<Tile>>

    @Query("SELECT * FROM tiles WHERE accountId = :accountId ORDER BY positionIndex, id")
    fun observeByAccount(accountId: String): Flow<List<Tile>>

    @Insert
    suspend fun insert(tile: Tile)

    @Update
    suspend fun update(tile: Tile)

    @Delete
    suspend fun delete(tile: Tile)

    @Query("SELECT MAX(positionIndex) FROM tiles WHERE accountId = :accountId")
    suspend fun maxPosition(accountId: String): Int?

    @Query("SELECT COUNT(*) FROM tiles")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM tiles WHERE accountId = :accountId")
    suspend fun countByAccount(accountId: String): Int
}

@Database(
    entities = [Tile::class, MqttAccount::class],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun tileDao(): TileDao
    abstract fun mqttAccountDao(): MqttAccountDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tiles ADD COLUMN accountId TEXT NOT NULL DEFAULT 'default'")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_tiles_accountId ON tiles(accountId)")
                db.execSQL("""CREATE TABLE IF NOT EXISTS mqtt_accounts (
                    id TEXT NOT NULL PRIMARY KEY,
                    name TEXT NOT NULL,
                    host TEXT NOT NULL,
                    port INTEGER NOT NULL,
                    username TEXT NOT NULL,
                    passwordCipherText TEXT NOT NULL,
                    passwordIv TEXT NOT NULL,
                    clientId TEXT NOT NULL,
                    tls INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL
                )""")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tiles ADD COLUMN widgetType TEXT NOT NULL DEFAULT 'SWITCH'")
                db.execSQL("ALTER TABLE tiles ADD COLUMN deviceId TEXT NOT NULL DEFAULT 'esp1'")
                db.execSQL("ALTER TABLE tiles ADD COLUMN unit TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tiles ADD COLUMN minValue REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tiles ADD COLUMN maxValue REAL NOT NULL DEFAULT 100")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tiles ADD COLUMN iconKey TEXT NOT NULL DEFAULT 'lightbulb'")
                db.execSQL("ALTER TABLE tiles ADD COLUMN colorOn INTEGER NOT NULL DEFAULT 4280640491")
                db.execSQL("ALTER TABLE tiles ADD COLUMN colorOff INTEGER NOT NULL DEFAULT 4284773515")
                db.execSQL("ALTER TABLE tiles ADD COLUMN columnSpan INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE tiles ADD COLUMN rowSpan INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE tiles ADD COLUMN positionIndex INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tiles ADD COLUMN statusMatchMode TEXT NOT NULL DEFAULT 'EXACT'")
            }
        }
    }
}
