package com.noviahome.iotmqtt.ui

import androidx.compose.foundation.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.noviahome.iotmqtt.data.*
import com.noviahome.iotmqtt.mqtt.MqttManager
import com.noviahome.iotmqtt.ui.components.TileDialog
import com.google.gson.JsonParser
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.util.UUID

private val Blue = Color(0xFF2563EB)
private val Cyan = Color(0xFF06B6D4)
private val Mint = Color(0xFF10B981)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun N2App(
    dao: TileDao,
    accountDao: MqttAccountDao,
    store: SettingsStore,
    mqtt: MqttManager
) {
    val scope = rememberCoroutineScope()
    val allTiles by dao.observeAll().collectAsState(initial = emptyList())
    val accounts by accountDao.observeAll().collectAsState(initial = emptyList())
    val settings by store.settings.collectAsState(initial = MqttSettings())
    var activeAccountId by remember { mutableStateOf(DEFAULT_ACCOUNT_ID) }
    val activeAccount = accounts.firstOrNull { it.id == activeAccountId }
    val tiles = allTiles.filter { it.accountId == activeAccountId }

    var page by remember { mutableStateOf("Home") }
    var status by remember { mutableStateOf("Terputus") }
    var editMode by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()
    var draggingTileId by remember { mutableStateOf<Long?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var editing by remember { mutableStateOf<Tile?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<MqttAccount?>(null) }
    var showAccountForm by remember { mutableStateOf(false) }
    var sidebarExpanded by remember { mutableStateOf(false) }
    var dark by remember { mutableStateOf(false) }
    var logs by remember { mutableStateOf(listOf<String>()) }
    var toast by remember { mutableStateOf("") }
    var latestValues by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }

    val currentTiles by rememberUpdatedState(tiles)

    LaunchedEffect(settings) {
        // Import legacy settings only after a broker host is available.
        if (accountDao.count() == 0 && settings.host.isNotBlank()) {
            val encrypted = runCatching { MqttCredentialCipher.encrypt(settings.password) }
                .getOrElse { "" to "" }
            accountDao.insert(
                MqttAccount(
                    id = DEFAULT_ACCOUNT_ID,
                    name = settings.name.ifBlank { "EMQX Cloud" },
                    host = settings.host,
                    port = settings.port,
                    username = settings.username,
                    passwordCipherText = encrypted.first,
                    passwordIv = encrypted.second,
                    clientId = settings.clientId,
                    tls = settings.tls,
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        // Dashboard intentionally starts empty. Users add only the widgets they need.
    }

    LaunchedEffect(activeAccountId, tiles) {
        mqtt.setTopics(tiles.filter { it.subTopic.isNotBlank() }.map { it.subTopic to it.qos })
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
                }.getOrNull()

                currentTiles.filter { it.subTopic == topic }.forEach { tile ->
                    val parsedValue = if (tile.jsonPath.isBlank()) payload.trim() else json?.let { readJsonPath(it, tile.jsonPath) }
                    val value = parsedValue ?: payload.trim()
                    latestValues = latestValues + (tile.id to value)
                    if (tile.widgetType == "SWITCH") {
                        val normalized = value.trim().trim('"', '\'')
                        val onPayload = tile.payloadOn.trim().trim('"', '\'')
                        val offPayload = tile.payloadOff.trim().trim('"', '\'')
                        val isOn = onPayload.isNotEmpty() && if (tile.statusMatchMode == "CONTAINS") {
                            normalized.contains(onPayload, ignoreCase = true)
                        } else normalized.equals(onPayload, ignoreCase = true)
                        val isOff = offPayload.isNotEmpty() && if (tile.statusMatchMode == "CONTAINS") {
                            normalized.contains(offPayload, ignoreCase = true)
                        } else normalized.equals(offPayload, ignoreCase = true)
                        // Ignore unknown payloads; do not force a switch OFF on unrelated telemetry.
                        if (isOn || isOff) dao.update(tile.copy(isOn = isOn))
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
            floatingActionButton = {
                if (page == "Home") FloatingActionButton(
                    onClick = { editing = null; showForm = true },
                    containerColor = Blue,
                    contentColor = Color.White
                ) { Icon(Icons.Default.Add, contentDescription = "Tambah tile") }
            }
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(pad)) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp)
                ) {
                if (page != "Home") {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { sidebarExpanded = !sidebarExpanded }) {
                            Icon(Icons.Default.Menu, contentDescription = if (sidebarExpanded) "Tutup sidebar" else "Buka sidebar")
                        }
                        Text(page, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                }
                if (page == "Home") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 22.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { sidebarExpanded = !sidebarExpanded }) {
                                Icon(Icons.Default.Menu, contentDescription = if (sidebarExpanded) "Tutup sidebar" else "Buka sidebar")
                            }
                            Box(
                                Modifier.size(38.dp).background(Brush.linearGradient(listOf(Blue, Cyan)), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) { Icon(Icons.Default.Hub, contentDescription = "Identitas N2 IOT", tint = Color.White, modifier = Modifier.size(23.dp)) }
                            Spacer(Modifier.width(10.dp))
                            Text("N2 IOT", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = { page = "Akun" }) {
                            Icon(Icons.Default.AccountCircle, contentDescription = "Akun")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(activeAccount?.name ?: "Akun belum dipilih", fontWeight = FontWeight.SemiBold)
                            Text(status, color = if (status.startsWith("Terhubung")) Mint else Color(0xFFDC5555))
                        }
                        TextButton(onClick = { page = "Akun" }) { Text("Ganti akun") }
                    }
                    /* status is shown with active account above */
                    /*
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
                    */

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
                                "${tiles.size} komponen dashboard",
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
                            "Perangkat",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        FilledTonalButton(onClick = { editMode = !editMode }) {
                            Icon(if (editMode) Icons.Default.Check else Icons.Default.Edit, null)
                            Spacer(Modifier.width(5.dp))
                            Text(if (editMode) "Simpan perubahan" else "Edit dashboard")
                        }
                    }

                    if (tiles.isEmpty()) {
                        Card(Modifier.fillMaxWidth().padding(top = 12.dp), colors = CardDefaults.cardColors(containerColor = if (dark) Color(0xFF1B2029) else Color.White)) {
                            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.DashboardCustomize, null, tint = Blue, modifier = Modifier.size(42.dp))
                                Spacer(Modifier.height(10.dp))
                                Text("Dashboard masih kosong", fontWeight = FontWeight.Bold)
                                Text("Tambahkan komponen pertama melalui tombol +", color = Color.Gray)
                            }
                        }
                    }

                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    val columnCount = if (maxWidth < 600.dp) 2 else 4
                    LazyVerticalGrid(
                        modifier = Modifier.fillMaxSize(),
                        state = gridState,
                        columns = GridCells.Fixed(columnCount),
                        contentPadding = PaddingValues(bottom = 90.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(tiles, key = { it.id }, span = { tile -> GridItemSpan(tile.columnSpan.coerceIn(1, columnCount)) }) { tile ->
                            val tileAccent by animateColorAsState(if (tile.isOn) Color(tile.colorOn.toInt()) else Color(tile.colorOff.toInt()), label = "tile-status-color")
                            val tileBackground by animateColorAsState(
                                if (tile.isOn) Color(tile.colorOn.toInt()).copy(alpha = if (dark) .24f else .11f)
                                else Color(tile.colorOff.toInt()).copy(alpha = if (dark) .20f else .07f),
                                label = "tile-background-color"
                            )
                            Card(
                                shape = RoundedCornerShape(24.dp),
                                colors = CardDefaults.cardColors(containerColor = tileBackground),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = if (tile.rowSpan >= 2) 290.dp else 150.dp)
                                    .graphicsLayer {
                                        if (draggingTileId == tile.id) {
                                            translationX = dragOffset.x
                                            translationY = dragOffset.y
                                            scaleX = 1.035f; scaleY = 1.035f
                                        }
                                    }
                                    .pointerInput(tile.id, editMode) {
                                        if (editMode) detectDragGesturesAfterLongPress(
                                            onDragStart = { draggingTileId = tile.id; dragOffset = Offset.Zero },
                                            onDrag = { change, amount ->
                                                change.consume()
                                                dragOffset += amount
                                                val currentInfo = gridState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == tile.id }
                                                if (currentInfo != null) {
                                                    val centerX = currentInfo.offset.x + currentInfo.size.width / 2 + dragOffset.x
                                                    val centerY = currentInfo.offset.y + currentInfo.size.height / 2 + dragOffset.y
                                                    val target = gridState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                                                        centerX >= info.offset.x && centerX <= info.offset.x + info.size.width && centerY >= info.offset.y && centerY <= info.offset.y + info.size.height
                                                    }
                                                    val from = currentTiles.indexOfFirst { it.id == tile.id }
                                                    val to = target?.let { info -> currentTiles.indexOfFirst { it.id == info.key } } ?: -1
                                                    if (from >= 0 && to >= 0 && from != to) {
                                                        val reordered = currentTiles.toMutableList().apply { add(to, removeAt(from)) }
                                                        scope.launch { reordered.forEachIndexed { index, item -> if (item.positionIndex != index) dao.update(item.copy(positionIndex = index)) } }
                                                        dragOffset = Offset.Zero
                                                    }
                                                }
                                            },
                                            onDragEnd = { draggingTileId = null; dragOffset = Offset.Zero },
                                            onDragCancel = { draggingTileId = null; dragOffset = Offset.Zero }
                                        )
                                    }
                                    .combinedClickable(
                                        onClick = {
                                            if (!editMode && tile.widgetType in listOf("SWITCH", "BUTTON") && tile.publishEnabled) {
                                                if (!mqtt.isConnected()) {
                                                    toast = "MQTT belum terhubung"
                                                } else {
                                                    scope.launch {
                                                        runCatching {
                                                            if (tile.widgetType == "BUTTON") {
                                                                mqtt.publish(tile.pubTopic, tile.payloadOn, tile.qos, tile.retained)
                                                                delay(250)
                                                                if (tile.payloadOff.isNotBlank()) mqtt.publish(tile.pubTopic, tile.payloadOff, tile.qos, tile.retained)
                                                            } else {
                                                                mqtt.publish(tile.pubTopic, if (tile.isOn) tile.payloadOff else tile.payloadOn, tile.qos, tile.retained)
                                                            }
                                                            logs = (listOf("OUT ${tile.pubTopic}") + logs).take(100)
                                                        }.onFailure {
                                                            toast = it.message ?: "Gagal mengirim"
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                        onLongClick = { }
                                    )
                            ) {
                                Column(Modifier.padding(16.dp)) {
                                    if (editMode) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.DragIndicator, "Geser untuk mengurutkan", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Row {
                                            IconButton(onClick = { editing = tile; showForm = true }, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.Edit, "Edit tile", modifier = Modifier.size(17.dp)) }
                                            IconButton(onClick = { scope.launch { dao.insert(tile.copy(id = 0, name = "${tile.name} (salinan)", positionIndex = (tiles.maxOfOrNull { it.positionIndex } ?: -1) + 1)) } }, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.ContentCopy, "Duplikat tile", modifier = Modifier.size(17.dp)) }
                                            IconButton(onClick = { scope.launch { dao.delete(tile) } }, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.DeleteOutline, "Hapus tile", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(17.dp)) }
                                        }
                                    }
                                    Box(
                                        Modifier
                                            .size(48.dp)
                                            .background(
                                                if (tile.isOn) Color(tile.colorOn.toInt()).copy(alpha = .16f)
                                                else Color(tile.colorOff.toInt()).copy(alpha = .14f),
                                                RoundedCornerShape(50)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            when (tile.iconKey) {
                                                "power" -> Icons.Default.Power; "thermostat" -> Icons.Default.Thermostat
                                                "water" -> Icons.Default.WaterDrop; "door" -> Icons.Default.DoorFront
                                                "fan" -> Icons.Default.Air; "bolt" -> Icons.Default.Bolt
                                                "sensor" -> Icons.Default.Sensors; "camera" -> Icons.Default.CameraAlt
                                                "router" -> Icons.Default.Router; "speed" -> Icons.Default.Speed
                                                "tune" -> Icons.Default.Tune; "chart" -> Icons.Default.ShowChart
                                                "timer" -> Icons.Default.Timer; "lock" -> Icons.Default.Lock
                                                "wifi" -> Icons.Default.Wifi; else -> Icons.Default.Lightbulb
                                            }, null, tint = if (tile.isOn) Color(tile.colorOn.toInt()) else Color(tile.colorOff.toInt())
                                        )
                                    }

                                    Spacer(Modifier.height(12.dp))
                                    Text(tile.name, fontWeight = FontWeight.Bold)
                                    Text(tile.widgetType, color = Blue, style = MaterialTheme.typography.labelSmall)
                                    if (tile.widgetType == "SWITCH") {
                                        Text(if (tile.isOn) "Menyala" else "Mati", color = if (tile.isOn) Mint else Color.Gray)
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            Switch(
                                                checked = tile.isOn,
                                                enabled = !editMode && tile.publishEnabled && mqtt.isConnected(),
                                                onCheckedChange = { desired ->
                                                    if (!mqtt.isConnected()) toast = "MQTT belum terhubung"
                                                    else scope.launch {
                                                        runCatching { mqtt.publish(tile.pubTopic, if (desired) tile.payloadOn else tile.payloadOff, tile.qos, tile.retained) }
                                                            .onFailure { toast = it.message ?: "Gagal" }
                                                    }
                                                }
                                            )
                                        }
                                    } else if (tile.widgetType == "BUTTON") {
                                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                                            Text("Tekan untuk menjalankan", modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.onSecondaryContainer)
                                        }
                                    } else if (tile.widgetType == "SLIDER") {
                                        val incomingSliderValue = latestValues[tile.id]?.toFloatOrNull()
                                            ?.takeIf { it.isFinite() }
                                            ?.coerceIn(tile.minValue, tile.maxValue) ?: tile.minValue
                                        var sliderValue by remember(tile.id, latestValues[tile.id]) {
                                            mutableFloatStateOf(incomingSliderValue)
                                        }
                                        Text("${sliderValue} ${tile.unit}".trim(), style = MaterialTheme.typography.titleMedium)
                                        Slider(
                                            value = sliderValue,
                                            onValueChange = { sliderValue = it },
                                            onValueChangeFinished = {
                                                if (mqtt.isConnected() && tile.publishEnabled) {
                                                    scope.launch {
                                                        runCatching { mqtt.publish(tile.pubTopic, sliderValue.toString(), tile.qos, tile.retained) }
                                                            .onFailure { toast = it.message ?: "Gagal mengirim nilai slider" }
                                                    }
                                                } else if (!editMode && tile.publishEnabled) toast = "MQTT belum terhubung"
                                            },
                                            valueRange = tile.minValue..tile.maxValue,
                                            enabled = !editMode && tile.publishEnabled && mqtt.isConnected()
                                        )
                                    } else {
                                        val value = latestValues[tile.id]
                                        Text(value?.let { "$it ${tile.unit}".trim() } ?: "Menunggu data…", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                                        Text("${tile.deviceId} • ${tile.subTopic}", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                    }
                                }
                            }
                        }
                    }
                    }

                } else if (page == "Akun") {
                    AccountManagementPage(
                        accounts = accounts,
                        activeId = activeAccountId,
                        connected = mqtt.isConnected(),
                        onSelect = { id ->
                            if (id != activeAccountId) {
                                mqtt.disconnect()
                                activeAccountId = id
                                status = "Terputus"
                                toast = "Akun dipilih. Tekan Hubungkan untuk memakai broker ini."
                            }
                        },
                        onAdd = { editingAccount = null; showAccountForm = true },
                        onEdit = { editingAccount = it; showAccountForm = true },
                        onDelete = { account ->
                            scope.launch {
                                if (account.id == activeAccountId && mqtt.isConnected()) mqtt.disconnect()
                                allTiles.filter { it.accountId == account.id }.forEach { dao.delete(it) }
                                accountDao.deleteById(account.id)
                                if (activeAccountId == account.id) activeAccountId = DEFAULT_ACCOUNT_ID
                                toast = "Akun dan perangkat terkait dihapus"
                            }
                        },
                        onConnect = { account ->
                            scope.launch {
                                runCatching {
                                    val password = MqttCredentialCipher.decrypt(account.passwordCipherText, account.passwordIv)
                                    val config = MqttSettings(account.name, account.host, account.port, account.username, password, account.clientId, account.tls)
                                    mqtt.disconnect()
                                    mqtt.setTopics(allTiles.filter { it.accountId == account.id }.map { it.subTopic to it.qos })
                                    mqtt.connect(config)
                                    activeAccountId = account.id
                                }.onFailure { toast = it.message ?: "Gagal menghubungkan akun" }
                            }
                        },
                        onMessage = { toast = it }
                    )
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
                AnimatedVisibility(
                    visible = sidebarExpanded,
                    enter = slideInHorizontally(animationSpec = tween(280, easing = FastOutSlowInEasing), initialOffsetX = { -it }) + fadeIn(animationSpec = tween(220)),
                    exit = slideOutHorizontally(animationSpec = tween(260, easing = FastOutSlowInEasing), targetOffsetX = { -it }) + fadeOut(animationSpec = tween(200)),
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Row(Modifier.fillMaxSize()) {
                        Surface(
                            modifier = Modifier
                                .widthIn(min = 250.dp, max = 292.dp)
                                .fillMaxHeight(),
                            color = if (dark) Color(0xFF171D28) else Color.White,
                            shadowElevation = 18.dp,
                            shape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
                        ) {
                            Column(Modifier.fillMaxSize().padding(18.dp)) {
                                Row(
                                    Modifier.fillMaxWidth().padding(bottom = 22.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            Modifier.size(46.dp).background(
                                                Brush.linearGradient(listOf(Blue, Cyan)),
                                                RoundedCornerShape(15.dp)
                                            ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.Hub, contentDescription = "Identitas N2 IOT", tint = Color.White, modifier = Modifier.size(27.dp))
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text("N2 IOT", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge)
                                            Text("Smart Device Control", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    IconButton(onClick = { sidebarExpanded = false }) {
                                        Icon(Icons.Default.Close, contentDescription = "Tutup sidebar")
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Spacer(Modifier.height(14.dp))
                                listOf(
                                    "Home" to Icons.Default.Home,
                                    "Perangkat" to Icons.Default.Devices,
                                    "Log" to Icons.Default.ReceiptLong,
                                    "Akun" to Icons.Default.AccountCircle,
                                    "Setting" to Icons.Default.Settings
                                ).forEach { (label, icon) ->
                                    NavigationDrawerItem(
                                        label = { Text(label, fontWeight = if (page == label) FontWeight.Bold else FontWeight.Normal) },
                                        selected = page == label,
                                        onClick = { page = label; sidebarExpanded = false },
                                        icon = { Icon(icon, contentDescription = label) },
                                        modifier = Modifier.padding(vertical = 3.dp),
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                Text("N2 IOT  •  MQTT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                            }
                        }
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(Color.Black.copy(alpha = 0.38f))
                                .clickable { sidebarExpanded = false }
                        )
                    }
                }
            }
        }

        if (showAccountForm) {
            AccountDialog(
                old = editingAccount,
                close = { showAccountForm = false; editingAccount = null },
                save = { account ->
                    scope.launch {
                        runCatching {
                            if (editingAccount == null) accountDao.insert(account) else accountDao.update(account)
                        }.onSuccess {
                            showAccountForm = false
                            editingAccount = null
                            toast = "Profil akun berhasil disimpan"
                        }.onFailure { toast = it.message ?: "Gagal menyimpan akun" }
                    }
                }
            )
        }

        if (showForm) {
            TileDialog(
                old = editing,
                accountId = activeAccountId,
                nextPosition = (tiles.maxOfOrNull { it.positionIndex } ?: -1) + 1,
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
                },
                duplicate = { tile ->
                    scope.launch {
                        dao.insert(tile.copy(id = 0, name = "${tile.name} (salinan)", positionIndex = (tiles.maxOfOrNull { it.positionIndex } ?: -1) + 1))
                        showForm = false; editing = null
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
private fun AccountManagementPage(
    accounts: List<MqttAccount>,
    activeId: String,
    connected: Boolean,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit,
    onEdit: (MqttAccount) -> Unit,
    onDelete: (MqttAccount) -> Unit,
    onConnect: (MqttAccount) -> Unit,
    onMessage: (String) -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 20.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Akun MQTT", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            IconButton(onClick = onAdd) { Icon(Icons.Default.Add, "Tambah akun") }
        }
        Text("Setiap akun memiliki daftar perangkat dan topic sendiri.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        accounts.forEach { account ->
            val active = account.id == activeId
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onSelect(account.id) },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = if (active) Blue.copy(alpha = .08f) else MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(account.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text("${account.host}:${account.port}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (active) AssistChip(onClick = {}, label = { Text(if (connected) "Aktif · Online" else "Dipilih") })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onSelect(account.id); onConnect(account) }, modifier = Modifier.weight(1f)) { Text("Hubungkan") }
                        OutlinedButton(onClick = { onEdit(account) }) { Text("Edit") }
                        IconButton(onClick = { onDelete(account) }) { Icon(Icons.Default.DeleteOutline, "Hapus") }
                    }
                }
            }
        }
        if (accounts.isEmpty()) Text("Belum ada akun MQTT. Tambahkan akun pertama.")
    }
}

@Composable
private fun AccountDialog(
    old: MqttAccount?,
    close: () -> Unit,
    save: (MqttAccount) -> Unit
) {
    var name by remember(old) { mutableStateOf(old?.name ?: "Broker MQTT Baru") }
    var host by remember(old) { mutableStateOf(old?.host ?: "") }
    var port by remember(old) { mutableStateOf((old?.port ?: 8883).toString()) }
    var username by remember(old) { mutableStateOf(old?.username ?: "") }
    var password by remember(old) { mutableStateOf("") }
    var showPassword by remember(old) { mutableStateOf(false) }
    var tls by remember(old) { mutableStateOf(old?.tls ?: true) }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (old == null) "Tambah akun MQTT" else "Edit akun MQTT") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                @Composable fun field(label: String, value: String, change: (String) -> Unit, secret: Boolean = false) {
                    OutlinedTextField(
                        value = value,
                        onValueChange = change,
                        label = { Text(label) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = if (secret && !showPassword) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
                        trailingIcon = if (secret) ({
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showPassword) "Sembunyikan password" else "Lihat password")
                            }
                        }) else null
                    )
                }
                field("Nama akun", name, { name = it })
                field("Host broker", host, { host = it })
                field("Port", port, { port = it })
                field("Username", username, { username = it })
                field(if (old == null) "Password" else "Password baru (kosongkan jika tetap)", password, { password = it }, true)
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(tls, { tls = it }); Text("Gunakan SSL/TLS") }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val cleanHost = host.trim().removePrefix("ssl://").removePrefix("mqtts://").removePrefix("tcp://").trimEnd('/')
                val cleanPort = port.toIntOrNull()
                if (name.isBlank() || cleanHost.isBlank() || cleanPort == null || cleanPort !in 1..65535) {
                    error = "Nama, host, dan port (1–65535) wajib valid"
                } else if (old == null && password.isBlank()) {
                    error = "Password wajib diisi untuk akun baru"
                } else {
                    val secret = if (password.isNotBlank()) runCatching { MqttCredentialCipher.encrypt(password) }.getOrElse { error = it.message ?: "Gagal mengenkripsi password"; return@TextButton } else old!!.passwordCipherText to old.passwordIv
                    val now = System.currentTimeMillis()
                    save(MqttAccount(old?.id ?: UUID.randomUUID().toString(), name.trim(), cleanHost, cleanPort, username.trim(), secret.first, secret.second, old?.clientId ?: "n2iot-${UUID.randomUUID()}", tls, old?.createdAt ?: now, now))
                }
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Batal") } }
    )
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
    var showPassword by remember(s) { mutableStateOf(false) }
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
                visualTransformation = if (secret && !showPassword) {
                    androidx.compose.ui.text.input.PasswordVisualTransformation()
                } else {
                    androidx.compose.ui.text.input.VisualTransformation.None
                },
                trailingIcon = if (secret) ({
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (showPassword) "Sembunyikan password" else "Lihat password")
                    }
                }) else null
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

private fun readJsonPath(root: com.google.gson.JsonElement, path: String): String? = runCatching {
    val normalized = path.trim().removePrefix("$").removePrefix(".")
    if (normalized.isBlank()) return@runCatching root.toString()
    var current = root
    for (part in normalized.split('.')) {
        current = if (part.contains('[')) {
            val name = part.substringBefore('[')
            val index = part.substringAfter('[').substringBefore(']').toIntOrNull() ?: return@runCatching null
            val arrayOrObject = if (name.isNotEmpty()) current.asJsonObject.get(name) else current
            if (arrayOrObject == null || !arrayOrObject.isJsonArray || index !in 0 until arrayOrObject.asJsonArray.size()) return@runCatching null
            arrayOrObject.asJsonArray.get(index)
        } else {
            if (!current.isJsonObject) return@runCatching null
            current.asJsonObject.get(part) ?: return@runCatching null
        }
    }
    if (current.isJsonNull) null else if (current.isJsonPrimitive) current.asString else current.toString()
}.getOrNull()

