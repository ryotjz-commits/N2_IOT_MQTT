package com.noviahome.iotmqtt.data

/** Stable user-defined configuration contract for every dashboard widget. */
data class TileConfig(
    val id: Long = 0,
    val accountId: String = DEFAULT_ACCOUNT_ID,
    val title: String,
    val icon: String = "lightbulb",
    val type: String = "SWITCH",
    val topicPublish: String = "",
    val topicSubscribe: String = "",
    val payloadOn: String = "ON",
    val payloadOff: String = "OFF",
    val qos: Int = 0,
    val retain: Boolean = false,
    val publishEnabled: Boolean = true,
    val minValue: Float = 0f,
    val maxValue: Float = 100f,
    val colorOn: Long = 0xFF2563EB,
    val colorOff: Long = 0xFF64748B,
    val columnSpan: Int = 1,
    val rowSpan: Int = 1,
    val positionIndex: Int = 0,
    val statusMatchMode: String = "EXACT",
    val jsonPath: String = "",
    val unit: String = ""
) {
    fun toEntity(): Tile = Tile(
        id = id, name = title, subTopic = topicSubscribe, jsonPath = jsonPath,
        pubTopic = topicPublish, payloadOn = payloadOn, payloadOff = payloadOff,
        qos = qos, retained = retain, publishEnabled = publishEnabled,
        accountId = accountId, widgetType = type, minValue = minValue, maxValue = maxValue,
        iconKey = icon, colorOn = colorOn, colorOff = colorOff,
        columnSpan = columnSpan.coerceIn(1, 4), rowSpan = rowSpan.coerceIn(1, 2),
        positionIndex = positionIndex, statusMatchMode = statusMatchMode, unit = unit
    )

    companion object {
        fun from(tile: Tile) = TileConfig(
            id = tile.id, accountId = tile.accountId, title = tile.name, icon = tile.iconKey,
            type = tile.widgetType, topicPublish = tile.pubTopic, topicSubscribe = tile.subTopic,
            payloadOn = tile.payloadOn, payloadOff = tile.payloadOff, qos = tile.qos,
            retain = tile.retained, publishEnabled = tile.publishEnabled,
            minValue = tile.minValue, maxValue = tile.maxValue, colorOn = tile.colorOn, colorOff = tile.colorOff,
            columnSpan = tile.columnSpan, rowSpan = tile.rowSpan, positionIndex = tile.positionIndex,
            statusMatchMode = tile.statusMatchMode, jsonPath = tile.jsonPath, unit = tile.unit
        )
    }
}
