package com.noviahome.iotmqtt.mqtt

import android.content.Context
import android.util.Log
import com.noviahome.iotmqtt.data.MqttSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.eclipse.paho.client.mqttv3.*
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import java.util.concurrent.CopyOnWriteArrayList

class MqttManager(context: Context) {
    private val appContext=context.applicationContext
    private var client: MqttClient?=null
    @Volatile var status: String="Terputus"; private set
    var onMessage: ((String,String)->Unit)?=null
    var onStatus: ((String)->Unit)?=null
    private val topics=CopyOnWriteArrayList<Pair<String,Int>>()
    fun setTopics(items: List<Pair<String,Int>>) {
        val next = items.distinctBy { it.first }
        val previous = topics.toList()
        topics.clear()
        topics.addAll(next)
        val active = client?.takeIf { it.isConnected } ?: return
        try {
            // Treat a QoS change as a subscription replacement, not as an unchanged topic.
            val removed = previous.filter { old -> next.none { it == old } }.map { it.first }.distinct()
            if (removed.isNotEmpty()) active.unsubscribe(removed.toTypedArray())
            next.filter { candidate -> previous.none { it == candidate } }
                .forEach { (topic, qos) -> active.subscribe(topic, qos) }
        } catch (e: Exception) {
            Log.e("N2IOT", "Gagal memperbarui subscription MQTT", e)
            status = "Gagal memperbarui topic: ${e.message}"
            onStatus?.invoke(status)
        }
    }
    suspend fun connect(s: MqttSettings) = withContext(Dispatchers.IO) {
        require(s.host.isNotBlank()) { "Host broker wajib diisi" }
        status="Menghubungkan..."; onStatus?.invoke(status)
        try {
            val scheme=if(s.tls) "ssl" else "tcp"
            val c=MqttClient("$scheme://${s.host}:${s.port}", s.clientId, MemoryPersistence())
            c.setCallback(object: MqttCallback {
                override fun connectionLost(cause: Throwable?) { status="Terputus"; onStatus?.invoke("Terputus: ${cause?.message ?: "koneksi hilang"}") }
                override fun messageArrived(topic:String, message:MqttMessage) { onMessage?.invoke(topic, message.toString()) }
                override fun deliveryComplete(token: IMqttDeliveryToken?) {}
            })
            val options=MqttConnectOptions().apply { isAutomaticReconnect=true; isCleanSession=true; connectionTimeout=15; keepAliveInterval=30; userName=s.username.takeIf { it.isNotBlank() }; password=s.password.takeIf { it.isNotBlank() }?.toCharArray() }
            c.connect(options); topics.forEach { (topic,qos)-> c.subscribe(topic,qos) }; client=c
            status="Terhubung"; onStatus?.invoke(status)
        } catch(e: Exception) { status="Terputus"; onStatus?.invoke("Gagal: ${e.message ?: "periksa host, kredensial, atau SSL/TLS"}"); throw e }
    }
    fun disconnect() { try { client?.disconnect() } finally { client=null; status="Terputus"; onStatus?.invoke(status) } }
    fun publish(topic:String,payload:String,qos:Int,retained:Boolean) {
        val c=client ?: throw IllegalStateException("MQTT belum terhubung")
        c.publish(topic,payload.toByteArray(Charsets.UTF_8),qos,retained)
    }
    fun isConnected()=client?.isConnected==true
}
