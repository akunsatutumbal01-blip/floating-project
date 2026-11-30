# Floating Project

Aplikasi Android floating assistant sederhana.

## Fitur
- Ikon mengambang transparan dan panel kecil
- Shortcut Google Lens untuk pencarian dari gambar
- Shortcut Google untuk pencarian teks
- Integrasi Gemini 2.0 Flash
- Foreground service agar tetap aktif

## Menjalankan
1. Buka folder ini di Android Studio.
2. Sinkronkan Gradle.
3. Jalankan di Android 8+.
4. Izinkan **Display over other apps**.
5. Masukkan Gemini API key ke SharedPreferences key `gemini_key` atau tambahkan Settings UI.

## Catatan
Versi awal membuka Google Lens/Google. Screenshot crop dan OCR langsung belum dilakukan sepenuhnya; dibutuhkan MediaProjection, MediaStore, dan ML Kit untuk menangkap area layar secara penuh.
