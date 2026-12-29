package com.noviahome.iotmqtt.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.noviahome.iotmqtt.data.Tile

private val tileIcons: List<Pair<String, ImageVector>> = listOf(
    "lightbulb" to Icons.Default.Lightbulb, "power" to Icons.Default.Power,
    "thermostat" to Icons.Default.Thermostat, "water" to Icons.Default.WaterDrop,
    "door" to Icons.Default.DoorFront, "fan" to Icons.Default.Air,
    "bolt" to Icons.Default.Bolt, "sensor" to Icons.Default.Sensors,
    "camera" to Icons.Default.CameraAlt, "router" to Icons.Default.Router,
    "speed" to Icons.Default.Speed, "tune" to Icons.Default.Tune,
    "chart" to Icons.Default.ShowChart, "timer" to Icons.Default.Timer,
    "lock" to Icons.Default.Lock, "wifi" to Icons.Default.Wifi
)
private val tileColors = listOf(0xFF2563EB, 0xFF0891B2, 0xFF059669, 0xFF7C3AED, 0xFFEA580C, 0xFFDB2777, 0xFF64748B, 0xFF334155).map { it.toLong() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TileDialog(
    old: Tile?, accountId: String, nextPosition: Int = 0,
    close: () -> Unit, add: (Tile) -> Unit, update: (Tile) -> Unit,
    delete: (Tile) -> Unit, duplicate: (Tile) -> Unit = {}
) {
    var name by remember(old) { mutableStateOf(old?.name ?: "Komponen Baru") }
    var type by remember(old) { mutableStateOf(old?.widgetType ?: "SWITCH") }
    var iconKey by remember(old) { mutableStateOf(old?.iconKey ?: "lightbulb") }
    var sub by remember(old) { mutableStateOf(old?.subTopic ?: "") }
    var pub by remember(old) { mutableStateOf(old?.pubTopic ?: "") }
    var on by remember(old) { mutableStateOf(old?.payloadOn ?: "ON") }
    var off by remember(old) { mutableStateOf(old?.payloadOff ?: "OFF") }
    var unit by remember(old) { mutableStateOf(old?.unit ?: "") }
    var minValue by remember(old) { mutableStateOf(old?.minValue?.toString() ?: "0") }
    var maxValue by remember(old) { mutableStateOf(old?.maxValue?.toString() ?: "100") }
    var jsonPath by remember(old) { mutableStateOf(old?.jsonPath ?: "") }
    var qos by remember(old) { mutableIntStateOf(old?.qos ?: 0) }
    var retain by remember(old) { mutableStateOf(old?.retained ?: false) }
    var publishEnabled by remember(old) { mutableStateOf(old?.publishEnabled ?: true) }
    var colorOn by remember(old) { mutableLongStateOf(old?.colorOn ?: tileColors[0]) }
    var colorOff by remember(old) { mutableLongStateOf(old?.colorOff ?: tileColors[6]) }
    var colSpan by remember(old) { mutableIntStateOf(old?.columnSpan ?: 1) }
    var rowSpan by remember(old) { mutableIntStateOf(old?.rowSpan ?: 1) }
    var statusMode by remember(old) { mutableStateOf(old?.statusMatchMode ?: "EXACT") }
    var iconPicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(.96f).fillMaxHeight(.94f).imePadding(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 8.dp) {
            Column(Modifier.fillMaxSize().padding(18.dp)) {
                Text(if (old == null) "Tambah tile" else "Konfigurasi tile", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Semua properti disimpan sebagai konfigurasi tile.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    @Composable fun field(label: String, value: String, change: (String) -> Unit, multi: Boolean = false) {
                        OutlinedTextField(value, change, label = { Text(label) }, modifier = Modifier.fillMaxWidth(), singleLine = !multi, minLines = if (multi) 2 else 1, maxLines = if (multi) 5 else 1)
                    }
                    field("Nama / label", name, { name = it })
                    Text("Ikon", style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val selectedIcon = tileIcons.firstOrNull { it.first == iconKey }?.second ?: Icons.Default.Lightbulb
                        Surface(shape = CircleShape, color = Color(colorOn.toInt()).copy(alpha = .15f)) { Icon(selectedIcon, null, tint = Color(colorOn.toInt()), modifier = Modifier.padding(12.dp).size(26.dp)) }
                        Spacer(Modifier.width(10.dp)); OutlinedButton(onClick = { iconPicker = true }) { Text("Pilih ikon") }
                    }
                    Text("Tipe tile", style = MaterialTheme.typography.labelLarge)
                    var typeExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = typeExpanded, onExpandedChange = { typeExpanded = it }) {
                        OutlinedTextField(type, {}, readOnly = true, modifier = Modifier.fillMaxWidth().menuAnchor(), label = { Text("Jenis komponen") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(typeExpanded) })
                        ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                            listOf("SWITCH", "BUTTON", "SLIDER", "SENSOR", "GAUGE", "CHART", "CAMERA").forEach { v -> DropdownMenuItem(text = { Text(v) }, onClick = { type = v; typeExpanded = false }) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) { field("Topic publish", pub, { pub = it }) }
                    }
                    field("Topic subscribe", sub, { sub = it })
                    field("Payload ON / tekan", on, { on = it }, true)
                    if (type != "BUTTON") field("Payload OFF / lepas", off, { off = it }, true)
                    field("JSON path (opsional, mis. $.ch1)", jsonPath, { jsonPath = it })
                    field("Unit", unit, { unit = it })
                    if (type == "SLIDER" || type == "GAUGE") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(minValue, { minValue = it }, label = { Text("Nilai minimum") }, modifier = Modifier.weight(1f), singleLine = true)
                            OutlinedTextField(maxValue, { maxValue = it }, label = { Text("Nilai maksimum") }, modifier = Modifier.weight(1f), singleLine = true)
                        }
                    }
                    Text("QoS", style = MaterialTheme.typography.labelLarge)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) { (0..2).forEach { value -> SegmentedButton(selected = qos == value, onClick = { qos = value }, shape = SegmentedButtonDefaults.itemShape(value, 3)) { Text(value.toString()) } } }
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(retain, { retain = it }); Text("Retain MQTT") }
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(publishEnabled, { publishEnabled = it }); Text("Aktifkan publish") }
                    Text("Warna tile", style = MaterialTheme.typography.labelLarge)
                    Text("Saat ON", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) { tileColors.forEach { c -> Box(Modifier.size(30.dp).background(Color(c.toInt()), CircleShape).clickable { colorOn = c }, contentAlignment = Alignment.Center) { if (colorOn == c) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(18.dp)) } } }
                    Text("Saat OFF", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) { tileColors.forEach { c -> Box(Modifier.size(30.dp).background(Color(c.toInt()), CircleShape).clickable { colorOff = c }, contentAlignment = Alignment.Center) { if (colorOff == c) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(18.dp)) } } }
                    Text("Ukuran grid", style = MaterialTheme.typography.labelLarge)
                    listOf(1 to 1, 2 to 1, 1 to 2, 2 to 2).forEach { (c, r) -> FilterChip(selected = colSpan == c && rowSpan == r, onClick = { colSpan = c; rowSpan = r }, label = { Text("${c}×${r}") }) }
                    Text("Pemetaan status masuk", style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(statusMode == "EXACT", { statusMode = "EXACT" }, label = { Text("Sama persis") })
                        Spacer(Modifier.width(8.dp)); FilterChip(statusMode == "CONTAINS", { statusMode = "CONTAINS" }, label = { Text("Mengandung") })
                    }
                    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    if (old != null) Row { TextButton(onClick = { duplicate(old) }) { Text("Duplikat") }; TextButton(onClick = { delete(old) }) { Text("Hapus", color = MaterialTheme.colorScheme.error) } } else Spacer(Modifier.width(1.dp))
                    Row { TextButton(onClick = close) { Text("Batal") }; Button(onClick = {
                        if (name.isBlank()) { error = "Nama tile wajib diisi"; return@Button }
                        if (publishEnabled && type in listOf("SWITCH", "BUTTON", "SLIDER") && pub.isBlank()) { error = "Topic publish wajib diisi"; return@Button }
                        if (type in listOf("SWITCH", "SENSOR", "GAUGE", "CHART", "CAMERA") && sub.isBlank()) { error = "Topic subscribe wajib diisi untuk menerima status/data"; return@Button }
                        val parsedMin = minValue.toFloatOrNull()
                        val parsedMax = maxValue.toFloatOrNull()
                        if (type in listOf("SLIDER", "GAUGE") && (parsedMin == null || parsedMax == null || !parsedMin.isFinite() || !parsedMax.isFinite() || parsedMax <= parsedMin)) {
                            error = "Rentang nilai tidak valid. Maksimum harus lebih besar dari minimum."; return@Button
                        }
                        val value = Tile(id = old?.id ?: 0, name = name.trim(), subTopic = sub.trim(), jsonPath = jsonPath.trim(), publishEnabled = publishEnabled, pubTopic = pub.trim(), payloadOn = on, payloadOff = off, qos = qos.coerceIn(0, 2), retained = retain, isOn = old?.isOn ?: false, accountId = old?.accountId ?: accountId, widgetType = type, deviceId = sub.trim().substringAfter("novia/", "").substringBefore("/"), unit = unit.trim(), minValue = parsedMin ?: 0f, maxValue = parsedMax ?: 100f, iconKey = iconKey, colorOn = colorOn, colorOff = colorOff, columnSpan = colSpan.coerceIn(1, 2), rowSpan = rowSpan.coerceIn(1, 2), positionIndex = old?.positionIndex ?: nextPosition, statusMatchMode = statusMode)
                        if (old == null) add(value) else update(value)
                    }) { Text("Simpan") } }
                }
            }
        }
    }
    if (iconPicker) AlertDialog(onDismissRequest = { iconPicker = false }, title = { Text("Pilih ikon") }, text = {
        LazyVerticalGrid(columns = GridCells.Fixed(4), modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tileIcons) { (key, vector) -> Surface(shape = RoundedCornerShape(12.dp), color = if (iconKey == key) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.clickable { iconKey = key; iconPicker = false }) { Icon(vector, key, modifier = Modifier.padding(12.dp).size(26.dp)) } }
        }
    }, confirmButton = { TextButton(onClick = { iconPicker = false }) { Text("Tutup") } })
}
