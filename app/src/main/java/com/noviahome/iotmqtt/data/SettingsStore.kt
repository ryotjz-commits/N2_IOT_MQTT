package com.noviahome.iotmqtt.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.store by preferencesDataStore("mqtt_settings")
data class MqttSettings(val name:String="EMQX Cloud", val host:String="", val port:Int=8883, val username:String="", val password:String="", val clientId:String="n2iot-${UUID.randomUUID()}", val tls:Boolean=true)
class SettingsStore(private val context: Context) {
    private val name= stringPreferencesKey("name"); private val host=stringPreferencesKey("host"); private val port=intPreferencesKey("port")
    private val username=stringPreferencesKey("username"); private val password=stringPreferencesKey("password"); private val client=stringPreferencesKey("client"); private val tls=booleanPreferencesKey("tls")
    val settings = context.store.data.map { p -> MqttSettings(p[name] ?: "EMQX Cloud", p[host] ?: "", p[port] ?: 8883, p[username] ?: "", p[password] ?: "", p[client] ?: "n2iot-${UUID.randomUUID()}", p[tls] ?: true) }
    suspend fun save(s:MqttSettings) { context.store.edit { p -> p[name]=s.name; p[host]=s.host; p[port]=s.port; p[username]=s.username; p[password]=s.password; p[client]=s.clientId; p[tls]=s.tls } }
}
