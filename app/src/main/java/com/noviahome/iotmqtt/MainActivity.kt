package com.noviahome.iotmqtt

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.room.Room
import com.noviahome.iotmqtt.data.*
import com.noviahome.iotmqtt.mqtt.MqttManager
import com.google.gson.JsonParser
import kotlinx.coroutines.launch

private val Blue = Color(0xFF2563EB)
private val Cyan = Color(0xFF06B6D4)
private val Mint = Color(0xFF10B981)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val db = Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "n2iot.db"
        ).addMigrations(AppDatabase.MIGRATION_1_2).build()

        val store = SettingsStore(applicationContext)
        val mqtt = MqttManager(applicationContext)

        setContent {
            N2App(db.tileDao(), store, mqtt)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun N2App(
    dao: TileDao,
    store: SettingsStore,
    mqtt: MqttManager
) {
    val scope = rememberCoroutineScope()
    val tiles by dao.observeAll().collectAsState(initial = emptyList())
    val settings by store.settings.collectAsState(initial = MqttSettings())

    var page by remember { mutableStateOf("Home") }
    var status by remember { mutableStateOf("Terputus") }
    var locked by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Tile?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var dark by remember { mutableStateOf(false) }
    var logs by remember { mutableStateOf(listOf<String>()) }
    var toast by remember { mutableStateOf("") }

    val currentTiles by rememberUpdatedState(tiles)

    LaunchedEffect(Unit) {
        if (dao.count() == 0) {
            (1..4).forEach { i ->
                dao.insert(
                    Tile(
                        name = "Channel $i",
                        subTopic = "novia/esp1/state/relay",
                        jsonPath = "$.ch$i",
                        pubTopic = "novia/esp1/cmd/relay",
                        payloadOn = "{\"ch$i\":1}",
                        payloadOff = "{\"ch$i\":0}"
                    )
                )
            }
        }
    }

    LaunchedEffect(tiles) {
        mqtt.setTopics(tiles.map { it.subTopic to it.qos })
    }

    DisposableEffect(mqtt) {
        mqtt.onStatus = { newStatus ->
            scope.launch {
                status = newStatus
            }
        }

        mqtt.onMessage = { topic, payload ->
            // Update Compose state on the main coroutine, not on the MQTT callback thread.
            scope.launch {
                logs = (listOf("IN  $topic  $payload") + logs).take(100)

                val json = runCatching {
                    JsonParser.parseString(payload).asJsonObject
                }.getOrNull() ?: return@launch

                currentTiles.forEach { tile ->
                    val key = tile.jsonPath.removePrefix("$.")
                    val value = json.get(key)?.asInt
                    if (value != null) {
                        dao.update(tile.copy(isOn = value != 0))
                    }
                }
            }
        }

        onDispose {
            mqtt.onMessage = null
            mqtt.onStatus = null
        }
    }

    MaterialTheme(
        colorScheme = if (dark) {
            darkColorScheme(primary = Blue)
        } else {
            lightColorScheme(primary = Blue)
        }
    ) {
        Scaffold(
            containerColor = if (dark) Color(0xFF0F1115) else Color(0xFFF7F8FA),
            bottomBar = {
                NavigationBar(
                    containerColor = if (dark) Color(0xFF191D25) else Color.White,
                    tonalElevation = 8.dp
                ) {
                    listOf(
                        "Home" to Icons.Default.Home,
                        "Perangkat" to Icons.Default.Devices,
                        "Log" to Icons.Default.ReceiptLong,
                        "Setting" to Icons.Default.Settings
                    ).forEach { (label, icon) ->
                        NavigationBarItem(
                            selected = page == label,
                            onClick = { page = label },
                            icon = { Icon(icon, null) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        ) { pad ->
            Column(
                Modifier
                    .padding(pad)
                    .fillMaxSize()
                    .padding(horizontal = 18.dp)
            ) {
                if (page == "Home") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 22.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "N2 IOT",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { page = "Setting" }) {
                            Icon(Icons.Default.AccountCircle, null)
                        }
                    }

                    Text(
                        status,
                        color = if (status.startsWith("Terhubung")) {
                            Mint
                        } else if (status.startsWith("Menghubungkan")) {
                            Color(0xFFD69E2E)
                        } else {
                            Color(0xFFDC5555)
                        }
                    )

                    Spacer(Modifier.height(16.dp))

                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            Modifier
                                .background(Brush.linearGradient(listOf(Blue, Cyan)))
                                .padding(20.dp)
                        ) {
                            Text(
                                "esp1",
                                color = Color.White,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (status.startsWith("Terhubung")) "Online" else "Offline",
                                color = Color.White
                            )
                            Text(
                                "${tiles.count { it.isOn }} dari ${tiles.size} relay menyala",
                                color = Color.White
                            )
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Relay",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(onClick = { locked = !locked }) {
                            Icon(
                                if (locked) Icons.Default.Lock else Icons.Default.LockOpen,
                                null
                            )
                            Text(if (locked) "Terkunci" else "Kunci")
                        }
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(bottom = 90.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(tiles, key = { it.id }) { tile ->
                            Card(
                                shape = RoundedCornerShape(24.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (dark) {
                                        Color(0xFF1B2029)
                                    } else {
                                        Color.White
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {
                                            if (!locked && tile.publishEnabled) {
                                                if (!mqtt.isConnected()) {
                                                    toast = "MQTT belum terhubung"
                                                } else {
                                                    scope.launch {
                                                        runCatching {
                                                            mqtt.publish(
                                                                tile.pubTopic,
                                                                if (tile.isOn) tile.payloadOff else tile.payloadOn,
                                                                tile.qos,
                                                                tile.retained
                                                            )
                                                            logs = (
                                                                listOf("OUT ${tile.pubTopic}") + logs
                                                            ).take(100)
                                                        }.onFailure {
                                                            toast = it.message ?: "Gagal mengirim"
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                        onLongClick = {
                                            if (!locked) {
                                                editing = tile
                                                showForm = true
                                            }
                                        }
                                    )
                            ) {
                                Column(Modifier.padding(16.dp)) {
                                    Box(
                                        Modifier
                                            .size(48.dp)
                                            .background(
                                                if (tile.isOn) Blue.copy(alpha = .12f)
                                                else Color(0xFFF0F2F5),
                                                RoundedCornerShape(50)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.Lightbulb,
                                            null,
                                            tint = if (tile.isOn) Blue else Color.Gray
                                        )
                                    }

                                    Spacer(Modifier.height(12.dp))
                                    Text(tile.name, fontWeight = FontWeight.Bold)
                                    Text(
                                        if (tile.isOn) "Menyala" else "Mati",
                                        color = if (tile.isOn) Mint else Color.Gray
                                    )

                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        Switch(
                                            checked = tile.isOn,
                                            onCheckedChange = {
                                                if (!locked && tile.publishEnabled) {
                                                    if (!mqtt.isConnected()) {
                                                        toast = "MQTT belum terhubung"
                                                    } else {
                                                        scope.launch {
                                                            runCatching {
                                                                mqtt.publish(
                                                                    tile.pubTopic,
                                                                    if (tile.isOn) tile.payloadOff else tile.payloadOn,
                                                                    tile.qos,
                                                                    tile.retained
                                                                )
                                                            }.onFailure {
                                                                toast = it.message ?: "Gagal"
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    FloatingActionButton(
                        onClick = {
                            editing = null
                            showForm = true
                        },
                        containerColor = Blue,
                        contentColor = Color.White,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Icon(Icons.Default.Add, null)
                    }
                } else if (page == "Setting") {
                    ConnectionPage(
                        settings,
                        save = { updated ->
                            scope.launch {
                                runCatching { store.save(updated) }
                                    .onSuccess { toast = "Pengaturan MQTT berhasil disimpan" }
                                    .onFailure { toast = it.message ?: "Gagal menyimpan pengaturan" }
                            }
                        },
                        connect = { updated ->
                            scope.launch {
                                toast = "Menghubungkan ke broker MQTT..."
                                runCatching {
                                    store.save(updated)
                                    mqtt.connect(updated)
                                }.onFailure {
                                    toast = it.message ?: "Gagal menghubungkan MQTT"
                                }
                            }
                        },
                        disconnect = {
                            mqtt.disconnect()
                            toast = "Perintah disconnect dijalankan"
                        },
                        message = { toast = it }
                    )
                } else if (page == "Log") {
                    Text(
                        "Log MQTT",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 20.dp)
                    )
                    logs.forEach { log ->
                        Text(
                            log,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                                .background(
                                    if (dark) Color(0xFF202630) else Color.White,
                                    RoundedCornerShape(14.dp)
                                )
                                .padding(12.dp)
                        )
                    }
                } else {
                    Text(
                        "Perangkat",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "esp1 · ${if (status.startsWith("Terhubung")) "Online" else "Offline"}"
                    )
                }
            }
        }

        if (showForm) {
            TileDialog(
                old = editing,
                close = {
                    showForm = false
                    editing = null
                },
                add = { tile ->
                    scope.launch {
                        try {
                            dao.insert(tile)
                            showForm = false
                            editing = null
                        } catch (e: Exception) {
                            toast = e.message ?: "Gagal menambahkan tile"
                        }
                    }
                },
                update = { tile ->
                    scope.launch {
                        try {
                            dao.update(tile)
                            showForm = false
                            editing = null
                        } catch (e: Exception) {
                            toast = e.message ?: "Gagal memperbarui tile"
                        }
                    }
                },
                delete = { tile ->
                    scope.launch {
                        try {
                            dao.delete(tile)
                            showForm = false
                            editing = null
                        } catch (e: Exception) {
                            toast = e.message ?: "Gagal menghapus tile"
                        }
                    }
                }
            )
        }

        if (toast.isNotBlank()) {
            AlertDialog(
                onDismissRequest = { toast = "" },
                confirmButton = {
                    TextButton(onClick = { toast = "" }) {
                        Text("OK")
                    }
                },
                text = { Text(toast) }
            )
        }
    }
}

@Composable
private fun ConnectionPage(
    s: MqttSettings,
    save: (MqttSettings) -> Unit,
    connect: (MqttSettings) -> Unit,
    disconnect: () -> Unit,
    message: (String) -> Unit
) {
    var name by remember(s) { mutableStateOf(s.name) }
    var host by remember(s) { mutableStateOf(s.host) }
    var port by remember(s) { mutableStateOf(s.port.toString()) }
    var user by remember(s) { mutableStateOf(s.username) }
    var pass by remember(s) { mutableStateOf(s.password) }
    var tls by remember(s) { mutableStateOf(s.tls) }

    fun buildSettings(): MqttSettings? {
        val cleanHost = host.trim()
        val cleanPort = port.trim().toIntOrNull()

        if (cleanHost.isBlank()) {
            message("Host broker wajib diisi")
            return null
        }
        if (cleanPort == null || cleanPort !in 1..65535) {
            message("Port harus berupa angka antara 1 sampai 65535")
            return null
        }
        if (user.isBlank()) {
            message("Username MQTT wajib diisi")
            return null
        }
        if (pass.isBlank()) {
            message("Password MQTT wajib diisi")
            return null
        }

        return s.copy(
            name = name.trim().ifBlank { "Novia" },
            host = cleanHost.removePrefix("ssl://").removePrefix("mqtts://")
                .removePrefix("tcp://").removeSuffix("/"),
            port = cleanPort,
            username = user.trim(),
            password = pass,
            tls = tls
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(top = 20.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            "Koneksi MQTT",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Masukkan alamat broker EMQX dan kredensial MQTT.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        @Composable
        fun field(
            label: String,
            value: String,
            onValueChange: (String) -> Unit,
            secret: Boolean = false
        ) {
            Text(label, color = Color.Gray)
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                visualTransformation = if (secret) {
                    androidx.compose.ui.text.input.PasswordVisualTransformation()
                } else {
                    androidx.compose.ui.text.input.VisualTransformation.None
                }
            )
        }

        field("Nama koneksi", name, { name = it })
        field("Host broker", host, { host = it })
        field("Port", port, { port = it })
        field("Username", user, { user = it })
        field("Password", pass, { pass = it }, true)

        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = tls, onCheckedChange = { tls = it })
            Text("Enable SSL/TLS")
        }

        Button(
            onClick = {
                buildSettings()?.let(save)
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp),
            shape = RoundedCornerShape(18.dp)
        ) {
            Text("Simpan pengaturan")
        }

        Button(
            onClick = {
                buildSettings()?.let(connect)
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp),
            shape = RoundedCornerShape(18.dp)
        ) {
            Text("Simpan & Connect")
        }

        OutlinedButton(
            onClick = disconnect,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
        ) {
            Text("Disconnect")
        }

        Text(
            "Untuk EMQX Cloud umumnya gunakan port 8883 dengan SSL/TLS aktif. Host diisi nama domain broker saja, tanpa https:// atau mqtts://.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TileDialog(
    old: Tile?,
    close: () -> Unit,
    add: (Tile) -> Unit,
    update: (Tile) -> Unit,
    delete: (Tile) -> Unit
) {
    var name by remember(old) { mutableStateOf(old?.name ?: "Channel Baru") }
    var sub by remember(old) { mutableStateOf(old?.subTopic ?: "novia/esp1/state/relay") }
    var path by remember(old) { mutableStateOf(old?.jsonPath ?: "$.ch1") }
    var pub by remember(old) { mutableStateOf(old?.pubTopic ?: "novia/esp1/cmd/relay") }
    var on by remember(old) { mutableStateOf(old?.payloadOn ?: "{\"ch1\":1}") }
    var off by remember(old) { mutableStateOf(old?.payloadOff ?: "{\"ch1\":0}") }
    var enabled by remember(old) { mutableStateOf(old?.publishEnabled ?: true) }

    AlertDialog(
        onDismissRequest = close,
        title = {
            Text(if (old == null) "Tambah tile" else "Edit tile")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                @Composable
                fun field(
                    label: String,
                    value: String,
                    onValueChange: (String) -> Unit
                ) {
                    Text(label)
                    OutlinedTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true
                    )
                }

                field("Nama", name, { name = it })
                field("Topic subscribe", sub, { sub = it })
                field("Extract JSON path", path, { path = it })

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = enabled,
                        onCheckedChange = { enabled = it }
                    )
                    Text("Enable publishing")
                }

                field("Topic publish", pub, { pub = it })
                field("Payload ON", on, { on = it })
                field("Payload OFF", off, { off = it })
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val tile = Tile(
                        id = old?.id ?: 0,
                        name = name,
                        subTopic = sub,
                        jsonPath = path,
                        publishEnabled = enabled,
                        pubTopic = pub,
                        payloadOn = on,
                        payloadOff = off,
                        isOn = old?.isOn ?: false
                    )

                    if (old == null) add(tile) else update(tile)
                }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            Row {
                if (old != null) {
                    TextButton(onClick = { delete(old) }) {
                        Text("Hapus", color = Color.Red)
                    }
                }
                TextButton(onClick = close) {
                    Text("Batal")
                }
            }
        }
    )
}
