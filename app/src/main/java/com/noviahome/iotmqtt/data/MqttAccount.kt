package com.noviahome.iotmqtt.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** A saved broker profile. Passwords are stored only as Android-Keystore ciphertext. */
@Entity(tableName = "mqtt_accounts")
data class MqttAccount(
    @PrimaryKey val id: String,
    val name: String,
    val host: String,
    val port: Int = 8883,
    val username: String = "",
    val passwordCipherText: String = "",
    val passwordIv: String = "",
    val clientId: String,
    val tls: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long
)

@Dao
interface MqttAccountDao {
    @Query("SELECT * FROM mqtt_accounts ORDER BY createdAt")
    fun observeAll(): Flow<List<MqttAccount>>

    @Query("SELECT * FROM mqtt_accounts WHERE id = :accountId LIMIT 1")
    suspend fun getById(accountId: String): MqttAccount?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(account: MqttAccount)

    @Update
    suspend fun update(account: MqttAccount)

    @Query("DELETE FROM mqtt_accounts WHERE id = :accountId")
    suspend fun deleteById(accountId: String)

    @Query("SELECT COUNT(*) FROM mqtt_accounts")
    suspend fun count(): Int
}
