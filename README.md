# Floating Project

Aplikasi Android floating assistant dengan ikon hampir transparan dan panel mengambang.

## Fitur
- Ikon dapat digeser dan otomatis menempel ke tepi layar
- Ikon menjadi sangat samar saat idle
- Panel mengambang kecil
- Google Lens untuk pencarian gambar
- Google Search untuk pencarian teks
- Tombol Ask AI membuka aplikasi Gemini milik Google
- Tidak memakai Gemini API dan tidak memerlukan API key
- Fallback otomatis ke situs Gemini jika aplikasi Gemini belum terpasang

## Menjalankan
1. Buka repo dengan Android Studio.
2. Sinkronkan Gradle.
3. Jalankan pada Android 8 atau lebih baru.
4. Izinkan **Display over other apps**.
5. Ketuk titik samar untuk membuka panel.

## Catatan
Versi ini membuka Google Lens dan Google Search. Crop area layar langsung memerlukan MediaProjection. Versi Gemini memakai aplikasi/situs Google bawaan dan tidak mengirim API key.
