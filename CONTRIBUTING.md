# Contributing

Terima kasih sudah ingin membantu LokalLM Studio.

## Sebelum mulai

1. Gunakan JDK 17 dan Android SDK Platform 34.
2. Build debug dengan `./gradlew assembleDebug` atau `.\gradlew.bat assembleDebug` di Windows.
3. Jangan commit keystore, password, API token, Hugging Face token, model AI, APK, atau file pribadi.
4. Jelaskan perubahan dan cara mengujinya di pull request.

## Laporan bug

Sertakan:

- versi LokalLM Studio;
- model HP, versi Android, dan ABI;
- model AI dan formatnya (`.litertlm` atau `.gguf`);
- langkah reproduksi;
- hasil yang diharapkan dan hasil sebenarnya;
- crash log setelah token/data pribadi dihapus.

## Perubahan kode

- Jaga kompatibilitas Android API 26+.
- Jangan memperluas akses file agent ke luar workspace aplikasi tanpa persetujuan eksplisit pengguna.
- Jangan melemahkan validasi URL private/LAN, token API, atau batas ukuran file/request tanpa alasan keamanan yang jelas.
- Uji perubahan UI pada layar kecil dan besar bila memungkinkan.
- Catat batas pengujian dengan jujur: compile saja, emulator, atau HP asli.
