# N2 IOT — Android Kotlin starter

Starter project native Kotlin + Jetpack Compose + Material 3, minSdk 24, package `com.noviahome.iotmqtt`.

## Fitur yang sudah disediakan
- MQTT Paho dengan TLS (`ssl://host:8883`), kredensial akun disimpan terenkripsi memakai Android Keystore (AES/GCM).
- Auto reconnect MQTT, subscribe topic unik dari tile saat connect.
- Room database untuk tile; dashboard 4 channel bawaan; parsing JSON path sederhana `$.ch1` sampai `$.ch4`.
- Publish payload ON/OFF, menunggu state dari pesan masuk untuk memperbarui tile.
- Log pesan masuk/keluar dasar; tambah/edit/hapus tile melalui tekan lama.
- GitHub Actions untuk menghasilkan debug APK.

## Catatan penting sebelum dipakai produksi
- Ini adalah starter source, bukan APK yang sudah ditandatangani/diuji pada perangkat. Tambahkan pengujian broker EMQX Anda.
- Password profil akun dan pengaturan broker legacy dienkripsi memakai Android Keystore. Instalasi lama yang masih memiliki password plaintext hanya membacanya untuk kompatibilitas; penyimpanan plaintext dihapus saat pengaturan disimpan ulang. Jika data aplikasi/Keystore dipulihkan secara parsial, password mungkin perlu dimasukkan ulang.
- Penanganan pesan masuk menggunakan JSON path satu tingkat (`$.ch1`), sesuai contoh channel. Belum mendukung JSONPath kompleks.
- Saat ini log disimpan sementara selama aplikasi berjalan; Room menyimpan tile, bukan histori log.
- Tombol Connect menggunakan setting tersimpan terakhir; tekan Simpan sebelum Connect setelah mengubah konfigurasi.
- Tema gelap dasar telah disiapkan pada state UI namun toggle pengaturan tema belum dibuat pada starter ini.

## Build dari HP lewat GitHub Actions
1. Ekstrak ZIP, lalu buat repository baru di GitHub (misalnya `n2-iot`).
2. Upload seluruh isi folder project ke repository. Pastikan `settings.gradle.kts`, `build.gradle.kts`, folder `app`, dan `.github` berada di root repository.
3. Buka tab **Actions** pada repository dan aktifkan workflow jika diminta.
4. Pilih **Build Android APK** → **Run workflow**.
5. Tunggu sampai job hijau/success, buka hasil run, scroll ke **Artifacts**, lalu unduh `N2-IOT-debug-apk`.
6. Ekstrak artifact ZIP, ambil `app-debug.apk`, lalu install di Android. Jika diminta, izinkan instalasi dari sumber tersebut.

## Konfigurasi EMQX
Isi Host dengan hostname EMQX Cloud saja (tanpa `ssl://`), port 8883, username/password dari EMQX, dan TLS aktif. Pastikan ACL broker mengizinkan subscribe `novia/esp1/state/relay` dan publish `novia/esp1/cmd/relay`.

## Multi-account UI foundation (stage 2)

This update adds an MQTT account management screen backed by the `mqtt_accounts` Room table. Broker passwords are encrypted with Android Keystore AES/GCM before being stored. Each new tile is assigned to the currently selected account, and the dashboard filters tiles by that account. The account screen supports adding, editing, deleting, selecting, and connecting broker profiles. The dashboard also includes a 1/2/3-column layout selector.

The existing single-broker DataStore settings are imported into the `default` account when a saved broker host is present. Existing device rows remain associated with `default` through the Room migration.

Build with the repository GitHub Actions workflow (`gradle :app:assembleDebug`). This source update has not been verified with a full Android Gradle build in the authoring environment.

## Dynamic tile foundation (Stage 5)

See `STAGE_5_DYNAMIC_TILE_FOUNDATION.md` for the Room v4 tile configuration model, editor options, grid layout, MQTT status reconciliation, and compatibility notes. Dashboard tiles are user-configured; new tiles no longer assume a particular relay or device topic.
