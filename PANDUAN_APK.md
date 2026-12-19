# Panduan Membuat, Memasang, dan Membagikan APK — LEMBATA PRIME

- **Nama Aplikasi:** LEMBATA PRIME
- **Versi:** 1.0.0 (`versionCode = 1`)
- **ID Paket:** `com.aistudio.lembataprime.xkvqwm`
- **Kompatibilitas:** Android 7.0 (API 24) ke atas, mendukung layar ponsel hingga tablet/lipat.

---

## Cara 1 — Unduh APK Langsung dari AI Studio (Tercepat)

1. Buka menu **Settings (Pengaturan)** pada proyek ini di AI Studio.
2. Pilih opsi untuk **membuat / mengunduh APK** (atau **AAB** untuk publikasi Google Play Store).
3. Setelah selesai, unduh file `.apk` dan kirimkan ke ponsel Anda atau bagikan ke orang lain melalui WhatsApp, Telegram, atau Google Drive.

## Cara 2 — Build Otomatis via GitHub (Download APK dari Browser)

1. Klik tombol **GitHub** pada chat/toolbar untuk mengirim proyek ini ke repositori GitHub Anda.
2. Workflow `.github/workflows/build-apk.yml` akan otomatis berjalan setiap kali Anda push ke branch `main`/`master` (atau jalankan manual dari tab **Actions**).
3. Opsional: tambahkan `YOUTUBE_API_KEY` di **Settings → Secrets and variables → Actions** agar pencarian & statistik kanal **DUKUNG KAMI** aktif penuh.
4. Setelah workflow selesai (centang hijau), buka hasil run tersebut lalu unduh artefak **`LEMBATA-PRIME-debug-apk`**. Ekstrak file ZIP untuk mendapatkan `app-debug.apk`.

## Cara 3 — Build Lokal di Android Studio

1. Ekspor proyek ini sebagai **ZIP**, lalu ekstrak ke komputer.
2. Buka folder proyek di **Android Studio** dan tunggu sinkronisasi Gradle selesai.
3. Siapkan `debug.keystore` jika belum tersedia (atau buat melalui `keytool`), lalu pilih:
   - **Build → Build Bundle(s) / APK(s) → Build APK(s)** untuk APK Debug.
   - **Build → Generate Signed Bundle / APK...** untuk APK Release / AAB Google Play.

---

## Cara Memasang APK di Ponsel Android

1. Salin atau unduh file `app-debug.apk` ke ponsel Android (minimal Android 7.0).
2. Ketuk file tersebut untuk memasangnya.
3. Jika muncul peringatan keamanan, pilih **Setelan** lalu aktifkan **"Izinkan dari sumber ini"** / **"Instal dari sumber tidak dikenal"**.
4. Ketuk **Instal**, lalu buka **LEMBATA PRIME** dan berikan izin akses media saat diminta agar galeri, video, dan musik lokal dapat dipindai.
