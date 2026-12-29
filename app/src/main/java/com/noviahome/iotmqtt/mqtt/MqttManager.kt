package com.noviahome.iotmqtt.mqtt

import android.content.Context
import android.util.Log
import com.noviahome.iotmqtt.data.MqttSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.eclipse.paho.client.mqttv3.*
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import java.util.concurrent.CopyOnWriteArrayList

/** Owns one MQTT connection and the subscriptions required by the active dashboard account. */
class MqttManager(context: Context) {
    @Suppress("unused")
    private val appContext = context.applicationContext

    @Volatile private var client: MqttClient? = null
    @Volatile var status: String = "Terputus"
        private set

    @Volatile var onMessage: ((String, String) -> Unit)? = null
    @Volatile var onStatus: ((String) -> Unit)? = null

    private val topics = CopyOnWriteArrayList<Pair<String, Int>>()

    @Synchronized
    fun setTopics(items: List<Pair<String, Int>>) {
        val next = items
            .filter { it.first.isNotBlank() }
            .map { it.first.trim() to it.second.coerceIn(0, 2) }
            .distinctBy { it.first }
        val previous = topics.toList()
        topics.clear()
        topics.addAll(next)

        val active = client?.takeIf { it.isConnected } ?: return
        try {
            val removed = previous
                .filter { old -> next.none { it == old } }
                .map { it.first }
                .distinct()
            if (removed.isNotEmpty()) active.unsubscribe(removed.toTypedArray())

            next.filter { candidate -> previous.none { it == candidate } }
                .forEach { (topic, qos) -> active.subscribe(topic, qos) }
        } catch (e: Exception) {
            Log.e("N2IOT", "Gagal memperbarui subscription MQTT", e)
            updateStatus("Gagal memperbarui topic: ${e.message ?: "unknown error"}")
        }
    }

    suspend fun connect(s: MqttSettings) = withContext(Dispatchers.IO) {
        require(s.host.isNotBlank()) { "Host broker wajib diisi" }
        require(s.port in 1..65535) { "Port MQTT tidak valid" }
        require(s.clientId.isNotBlank()) { "Client ID MQTT wajib diisi" }

        updateStatus("Menghubungkan...")
        disconnectInternal(announce = false)

        val scheme = if (s.tls) "ssl" else "tcp"
        val newClient = MqttClient("$scheme://${s.host.trim()}:${s.port}", s.clientId.trim(), MemoryPersistence())
        newClient.setCallback(object : MqttCallback {
            override fun connectionLost(cause: Throwable?) {
                updateStatus("Terputus: ${cause?.message ?: "koneksi hilang"}")
            }

            override fun messageArrived(topic: String, message: MqttMessage) {
                onMessage?.invoke(topic, message.toString())
            }

            override fun deliveryComplete(token: IMqttDeliveryToken?) = Unit
        })

        client = newClient
        try {
            val options = MqttConnectOptions().apply {
                isAutomaticReconnect = true
                isCleanSession = true
                connectionTimeout = 15
                keepAliveInterval = 30
                userName = s.username.takeIf { it.isNotBlank() }
                password = s.password.takeIf { it.isNotBlank() }?.toCharArray()
            }
            newClient.connect(options)
            topics.forEach { (topic, qos) -> newClient.subscribe(topic, qos) }
            updateStatus("Terhubung")
        } catch (e: Exception) {
            runCatching { if (newClient.isConnected) newClient.disconnect() }
            runCatching { newClient.close() }
            if (client === newClient) client = null
            updateStatus("Gagal: ${e.message ?: "periksa host, kredensial, atau SSL/TLS"}")
            throw e
        }
    }

    @Synchronized
    fun disconnect() = disconnectInternal(announce = true)

    private fun disconnectInternal(announce: Boolean) {
        val old = client
        client = null
        try {
            if (old?.isConnected == true) old.disconnect()
        } catch (e: Exception) {
            Log.w("N2IOT", "Disconnect MQTT mengalami error", e)
        } finally {
            try { old?.close() } catch (e: Exception) {
                Log.w("N2IOT", "Menutup client MQTT mengalami error", e)
            }
            if (announce) updateStatus("Terputus")
        }
    }

    @Synchronized
    fun publish(topic: String, payload: String, qos: Int, retained: Boolean) {
        require(topic.isNotBlank()) { "Topic publish wajib diisi" }
        require(qos in 0..2) { "QoS harus 0, 1, atau 2" }
        val active = client?.takeIf { it.isConnected }
            ?: throw IllegalStateException("MQTT belum terhubung")
        active.publish(topic.trim(), payload.toByteArray(Charsets.UTF_8), qos, retained)
    }

    fun isConnected(): Boolean = client?.isConnected == true

    private fun updateStatus(value: String) {
        status = value
        onStatus?.invoke(value)
    }
}
