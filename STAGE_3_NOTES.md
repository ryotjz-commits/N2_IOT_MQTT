# N2 IOT – Stage 3 foundation

## Changes
- Removed automatic creation of four demo relay tiles. A fresh dashboard starts empty.
- Added Room database version 3 with migration 2 -> 3.
- Added universal tile metadata: `widgetType`, `deviceId`, `unit`, `minValue`, `maxValue`.
- Tile editor can select SWITCH, SENSOR, DIMMER, GAUGE, CHART, or TIMER.
- MQTT telemetry is matched by the exact configured subscribe topic and extracted using a JSON path (including nested object/array paths).
- SWITCH components continue to publish the configured ON/OFF payload and update from MQTT feedback.
- Non-SWITCH components display incoming values and do not accidentally publish relay commands when tapped.
- Existing account separation and legacy tile defaults are retained.

## Firmware compatibility
The firmware baseline remains unchanged. Relay command topic and legacy `{"ch1":1}` payload compatibility are preserved. This stage does not yet implement the Android timer/schedule controls; those must be wired to the firmware's actual `cmd/timer` and `cmd/schedule` JSON contracts in the next integration step.

## Build
The source archive does not include a Gradle wrapper, and this environment does not have Gradle or the Android SDK installed. Run the repository's GitHub Actions workflow (`Build Android APK`) to perform the authoritative Android build.
