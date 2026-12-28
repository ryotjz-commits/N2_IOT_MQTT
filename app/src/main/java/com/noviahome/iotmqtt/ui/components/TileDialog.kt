package com.noviahome.iotmqtt.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.noviahome.iotmqtt.data.Tile

@Composable
fun TileDialog(
    old: Tile?,
    accountId: String,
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
    var widgetType by remember(old) { mutableStateOf(old?.widgetType ?: "SWITCH") }
    var unit by remember(old) { mutableStateOf(old?.unit ?: "") }

    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.92f).imePadding(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(Modifier.fillMaxSize().padding(20.dp)) {
                Text(if (old == null) "Tambah tile" else "Edit tile", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    @Composable
                    fun field(label: String, value: String, onValueChange: (String) -> Unit, multiline: Boolean = false) {
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                        OutlinedTextField(
                            value = value,
                            onValueChange = onValueChange,
                            modifier = Modifier.fillMaxWidth().then(if (multiline) Modifier.heightIn(min = 92.dp) else Modifier),
                            singleLine = !multiline,
                            minLines = if (multiline) 2 else 1,
                            maxLines = if (multiline) 4 else 1
                        )
                    }
                    field("Nama", name, { name = it })
                    Text("Jenis komponen")
                    var typeMenu by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { typeMenu = true }) { Text(widgetType) }
                        DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                            listOf("SWITCH", "SENSOR", "DIMMER", "GAUGE", "CHART", "TIMER").forEach { option ->
                                DropdownMenuItem(text = { Text(option) }, onClick = { widgetType = option; typeMenu = false })
                            }
                        }
                    }
                    field("Unit (mis. °C, %, V)", unit, { unit = it })
                    field("Topic subscribe", sub, { sub = it })
                    field("Extract JSON path", path, { path = it })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = enabled, onCheckedChange = { enabled = it })
                        Text("Enable publishing")
                    }
                    field("Topic publish", pub, { pub = it })
                    field("Payload ON", on, { on = it }, multiline = true)
                    field("Payload OFF", off, { off = it }, multiline = true)
                    Text("Contoh payload JSON: {\"ch1\":1} untuk ON dan {\"ch1\":0} untuk OFF", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
                Divider(Modifier.padding(vertical = 10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    if (old != null) TextButton(onClick = { delete(old) }) { Text("Hapus", color = Color.Red) } else Spacer(Modifier.width(8.dp))
                    Row {
                        TextButton(onClick = close) { Text("Batal") }
                        Button(onClick = {
                            val tile = Tile(
                                id = old?.id ?: 0, name = name, subTopic = sub, jsonPath = path,
                                publishEnabled = enabled, pubTopic = pub, payloadOn = on, payloadOff = off,
                                isOn = old?.isOn ?: false, accountId = old?.accountId ?: accountId,
                                widgetType = widgetType, deviceId = sub.substringAfter("novia/").substringBefore("/"), unit = unit
                            )
                            if (old == null) add(tile) else update(tile)
                        }) { Text("Simpan") }
                    }
                }
            }
        }
    )
}
