package com.noviahome.iotmqtt

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.room.Room
import com.noviahome.iotmqtt.data.AppDatabase
import com.noviahome.iotmqtt.data.SettingsStore
import com.noviahome.iotmqtt.mqtt.MqttManager
import com.noviahome.iotmqtt.ui.N2App

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val db = Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "n2iot.db"
        ).addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4).build()

        val store = SettingsStore(applicationContext)
        val mqtt = MqttManager(applicationContext)

        setContent {
            N2App(db.tileDao(), db.mqttAccountDao(), store, mqtt)
        }
    }
}
