package com.noviahome.iotmqtt.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.store by preferencesDataStore("mqtt_settings")

data class MqttSettings(
    val name: String = "EMQX Cloud",
    val host: String = "",
    val port: Int = 8883,
    val username: String = "",
    val password: String = "",
    val clientId: String = "n2iot-${UUID.randomUUID()}",
    val tls: Boolean = true
)

/** Legacy single-broker settings. Password is encrypted with Android Keystore before persistence. */
class SettingsStore(private val context: Context) {
    private val nameKey = stringPreferencesKey("name")
    private val hostKey = stringPreferencesKey("host")
    private val portKey = intPreferencesKey("port")
    private val usernameKey = stringPreferencesKey("username")
    private val legacyPasswordKey = stringPreferencesKey("password")
    private val passwordCipherKey = stringPreferencesKey("password_cipher")
    private val passwordIvKey = stringPreferencesKey("password_iv")
    private val clientKey = stringPreferencesKey("client")
    private val tlsKey = booleanPreferencesKey("tls")

    val settings = context.store.data.map { p ->
        val encryptedPassword = p[passwordCipherKey].orEmpty()
        val password = if (encryptedPassword.isNotEmpty()) {
            runCatching { MqttCredentialCipher.decrypt(encryptedPassword, p[passwordIvKey].orEmpty()) }
                .getOrDefault("")
        } else {
            // Read-only compatibility for installations that used the old plaintext preference.
            p[legacyPasswordKey].orEmpty()
        }
        MqttSettings(
            name = p[nameKey] ?: "EMQX Cloud",
            host = p[hostKey] ?: "",
            port = p[portKey] ?: 8883,
            username = p[usernameKey] ?: "",
            password = password,
            clientId = p[clientKey] ?: "n2iot-${UUID.randomUUID()}",
            tls = p[tlsKey] ?: true
        )
    }

    suspend fun save(s: MqttSettings) {
        val encrypted = MqttCredentialCipher.encrypt(s.password)
        context.store.edit { p ->
            p[nameKey] = s.name
            p[hostKey] = s.host
            p[portKey] = s.port
            p[usernameKey] = s.username
            p[passwordCipherKey] = encrypted.first
            p[passwordIvKey] = encrypted.second
            p.remove(legacyPasswordKey)
            p[clientKey] = s.clientId
            p[tlsKey] = s.tls
        }
    }
}
