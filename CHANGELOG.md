# Changelog

## Unreleased

- Menambah workflow GitHub Actions untuk build APK release arm64-v8a, x86_64, dan universal64.
- APK release otomatis diupload ke GitHub Release saat tag versi di-push atau workflow dijalankan manual.
- Caption release, checksum SHA-256, dan changelog commit dibuat otomatis.
- Release GitHub memakai keystore CI khusus di repo sehingga tidak perlu GitHub Secrets.

## 0.2.1 — 2026-12-31

- Memperbaiki crash `MlKitContext has not been initialized` saat melampirkan foto galeri/kamera.
- OCR sekarang diinisialisasi sebelum `InputImage` dibuat dan kegagalan OCR tidak membuat aplikasi crash.
- Menambah tombol email crash log ke developer, salin log, dan hapus log.
- Menambah tab Files / Workspace persisten untuk upload, file yang dibaca AI, jawaban tersimpan, dan file buatan AI.
- File dapat dibuka, teks/kode diedit, di-rename, di-export/share, dilampirkan lagi, atau dihapus.
- Menambah agent file tools dan endpoint API file.

## 0.2.0 — 2026-12-31

- Menambah dukungan GGUF selain LiteRT-LM.
- Search Hugging Face memverifikasi repo berisi file model yang didukung.
- Menambah multi-chat, search isi chat, hamburger menu, lampiran foto/file/PDF/audio, dan credit Created by Xnuvers007.
- Menambah OpenAI-compatible API, Web UI, host/port/token yang dapat diatur, dan tunnel Serveo/localhost.run.

## 0.1.2 — 2026-12-31

- Memperbaiki packaging resource Java/Kotlin yang menyebabkan error `Built-in class kotlin.Any is not found` saat load model.

## 0.1.1 — 2026-12-31

- Hardening startup, lazy initialization ML Kit/TTS, crash log, dan build arm64/universal64.

## 0.1.0 — 2026-12-31

- Rilis awal LokalLM Studio dengan model default Qwen3 0.6B INT4 yang diunduh dari dalam aplikasi.
