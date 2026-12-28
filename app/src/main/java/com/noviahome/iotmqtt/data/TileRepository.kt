package com.noviahome.iotmqtt.data

import kotlinx.coroutines.flow.Flow

/** Persistence boundary. UI observes flows and submits user-owned tile configurations here. */
class TileRepository(private val dao: TileDao) {
    fun observe(accountId: String): Flow<List<Tile>> = dao.observeByAccount(accountId)
    suspend fun add(config: TileConfig) = dao.insert(config.toEntity())
    suspend fun update(config: TileConfig) = dao.update(config.toEntity())
    suspend fun remove(tile: Tile) = dao.delete(tile)
    suspend fun duplicate(tile: Tile, nextPosition: Int) = dao.insert(
        tile.copy(id = 0, name = "${tile.name} (salinan)", positionIndex = nextPosition)
    )
}
