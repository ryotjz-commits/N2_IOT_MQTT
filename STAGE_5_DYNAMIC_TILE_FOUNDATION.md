# Stage 5 — Dynamic Tile Foundation

## Storage
- Room schema v4; migration 3 -> 4 adds icon, ON/OFF colors, grid spans, persistent position and inbound status matching mode.
- Every tile remains scoped by `accountId`.
- `TileConfig` is the user-facing configuration contract; `TileRepository` is the persistence boundary.
- New tiles have no hard-coded device or relay topic. The user supplies publish and subscribe topics and payloads.

## Tile editing
- Add, edit, delete and duplicate user-defined tiles.
- Icon picker, ON/OFF color palettes, QoS 0/1/2, retain, payloads, topic fields and status matching (exact/contains).
- Types exposed: SWITCH, BUTTON (momentary), SLIDER, SENSOR, GAUGE, CHART and CAMERA.
- Grid layout uses 2 columns on phone and 4 on wide screens. Column spans 1/2 are honored; row span controls tile height. Position order is stored in Room.
- Edit dashboard mode exposes drag ordering and per-tile edit/duplicate/delete actions. Changes are persisted to Room as they are made.

## MQTT behavior
- Subscriptions are rebuilt from non-empty user-configured subscribe topics for the active account.
- Switch state is reconciled from inbound payloads, using exact or contains matching; if JSON path is configured, the extracted value is compared.
- Switch/button/slider controls are disabled while MQTT is disconnected.
- Button publishes ON then OFF after a short momentary pulse.

## Compatibility
- Existing account records and tiles are preserved by Room migrations.
- Firmware is not modified; topic and payload formats remain user-configurable.
