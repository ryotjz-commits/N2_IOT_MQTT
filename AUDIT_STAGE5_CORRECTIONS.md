# Audit menyeluruh — N2 IOT Stage 5 Tile Switch Interaction Fix

Tanggal audit: 29 Desember 2026  
Basis audit: source ZIP yang diunggah, bukan hasil build APK pada perangkat.

## Koreksi yang diterapkan

1. **Tap tile saat MQTT terputus (bug interaksi):** kondisi sebelumnya mensyaratkan `mqtt.isConnected()` sebelum masuk ke handler, sehingga cabang yang seharusnya menampilkan pesan `MQTT belum terhubung` tidak pernah tercapai. Kondisi diperbaiki; tap SWITCH/BUTTON sekarang memberi feedback ketika offline.
2. **Pemetaan status SWITCH:** payload OFF kosong pada mode `CONTAINS` dapat cocok dengan semua pesan karena setiap string mengandung string kosong. Payload ON/OFF sekarang harus non-kosong, pencocokan tidak peka huruf besar/kecil, dan payload telemetry yang tidak dikenal diabaikan agar tidak mematikan switch secara keliru.
3. **SLIDER:** sebelumnya publish terjadi pada setiap gerakan jari, berpotensi membanjiri broker, sedangkan nilai slider kembali ke nilai telemetry/minimum. Sekarang nilai lokal mengikuti gerakan pengguna dan publish dilakukan sekali saat interaksi selesai. Nilai inbound tetap dapat menyinkronkan slider.
4. **Validasi editor tile:** SWITCH dan widget penerima data wajib memiliki subscribe topic; publish topic divalidasi untuk widget yang mengirim; rentang SLIDER/GAUGE harus berupa angka finite dengan maksimum lebih besar dari minimum. QoS, span, dan teks di-trim/dibatasi saat disimpan.
5. **Siklus hidup MQTT:** client lama ditutup sebelum koneksi baru, kegagalan connect membersihkan client setengah-terbuka, host/port/client ID divalidasi, topic kosong dibuang, QoS dibatasi, dan publish memeriksa koneksi serta topic.
6. **Penyimpanan password legacy:** password SettingsStore sekarang dienkripsi AES/GCM melalui Android Keystore. Key plaintext lama masih dibaca untuk migrasi kompatibilitas, tetapi dihapus saat pengguna menyimpan ulang pengaturan.
7. **Dokumentasi:** README diselaraskan dengan perilaku aktual dynamic tile dan penyimpanan kredensial.

## Temuan yang masih perlu diperhatikan

- **Build belum dapat diverifikasi di lingkungan audit ini:** tidak ada Gradle executable/wrapper dalam ZIP dan `gradle` tidak tersedia. Workflow GitHub Actions tetap menjadi jalur build yang disiapkan; wajib jalankan dan periksa hasil `:app:assembleDebug` sebelum instalasi.
- **Uji perangkat/broker belum dilakukan:** interaksi switch, reconnect, QoS 0/1/2, TLS, serta payload firmware harus diuji dengan broker dan ESP32 aktual.
- **Client ID:** setiap akun menggunakan client ID tersimpan. Jangan gunakan client ID yang sama untuk dua aplikasi/perangkat aktif karena broker dapat memutus salah satunya.
- **Status switch berbasis feedback:** switch tidak mengubah status permanen hanya dari publish; status final menunggu pesan pada subscribe topic. Pastikan firmware menerbitkan state yang sesuai dengan payload ON/OFF.
- **JSON path:** parser yang ada mendukung path object/array sederhana, bukan implementasi JSONPath penuh. Payload non-JSON atau path yang tidak cocok akan ditampilkan sebagai payload mentah.
- **Drag reorder:** penyimpanan urutan dilakukan melalui beberapa update Room. Untuk dashboard sangat besar, sebaiknya diganti transaksi batch; bukan penghalang utama untuk jumlah tile kecil.
- **DataStore legacy:** password plaintext lama tetap berada di perangkat sampai pengaturan disimpan ulang satu kali. Setelah save, key plaintext dihapus. Jika Android Keystore key hilang/tidak dapat diakses, kredensial perlu dimasukkan ulang.

## Area yang diperiksa

Struktur Gradle/Actions, Manifest, Activity, Room entity/DAO/migrations, akun MQTT, DataStore, enkripsi kredensial, MQTT lifecycle/publish/subscribe, dynamic tile model/repository, dialog konfigurasi tile, dashboard Compose, status masuk, interaksi SWITCH/BUTTON/SLIDER, dan dokumentasi Stage 5.

## Catatan kompatibilitas

Tidak ada perubahan pada nama package, database name, tabel/kolom Room, versi schema (v4), MQTT topic yang sudah tersimpan, payload default, atau kontrak konfigurasi akun. Tidak ada perubahan firmware.
