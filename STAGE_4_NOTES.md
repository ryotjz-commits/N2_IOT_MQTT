# N2 IOT Stage 4 – UI Structure & MQTT Payload Editor

## UI structure
- UI composables are now under `app/src/main/java/com/noviahome/iotmqtt/ui/`.
- `ui/N2App.kt` contains the application-level Compose UI and navigation.
- `ui/components/TileDialog.kt` contains the add/edit tile dialog.
- `MainActivity.kt` is reduced to Android startup, database/store/MQTT initialization, and rendering `N2App`.
- The left NavigationRail now displays its labels so the navigation reads more like a compact side menu.

## Tile editor and MQTT publishing
- The tile editor content remains vertically scrollable.
- Dialog applies IME padding so the on-screen keyboard does not cover the lower fields/actions.
- Payload ON and Payload OFF fields remain editable multi-line text inputs with larger touch/typing area.
- Default relay topics remain `novia/esp1/state/relay` and `novia/esp1/cmd/relay`.
- Default relay payloads remain `{"ch1":1}` and `{"ch1":0}`.
- Publish code continues to use the tile's `pubTopic`, `payloadOn`, `payloadOff`, `qos`, and `retained` values. No MQTT protocol behavior or firmware topic contract was intentionally changed.

## Compatibility
- Room entities, migrations, MQTT manager, account storage, and broker settings are unchanged.
- Firmware compatibility target remains the user's currently installed N2-IOT-MQTT-ONLY-STABLE-FIX1 firmware.

## Validation note
- Source-level checks and archive integrity are performed for this delivery.
- A Gradle APK build was not run in this environment because the project archive does not include a Gradle wrapper and a system Gradle executable is unavailable.
