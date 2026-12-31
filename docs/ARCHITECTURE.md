# Arsitektur LokalLM Studio

## Ringkasan

LokalLM Studio adalah aplikasi Android native Kotlin dengan UI programatik. Model AI tidak dibundel ke APK; pengguna mengunduh atau mengimpor model, lalu inference berjalan lokal di perangkat.

## Komponen utama

- `MainActivity.kt` — UI Chat, Models, Files, Device, Settings, drawer, lampiran, crash dialog, dan interaksi pengguna.
- `Models.kt` — katalog model, metadata, rekomendasi perangkat, dan profil HP.
- `LlmEngine.kt` — abstraksi engine LiteRT-LM dan GGUF/llama.cpp, streaming, thinking, multimodal, dan shared engine untuk UI/API.
- `AgentTools.kt` — web search, fetch URL, kalkulator, reminder, dan file tools.
- `ApiServer.kt` — HTTP server, OpenAI-compatible API, Web UI, endpoint file, foreground service, dan SSH tunnel.
- `FileWorkspace.kt` — penyimpanan persisten upload/file buatan AI, metadata sumber, dan status dibaca AI.
- `Services.kt` — application class, crash handler, download service, reminder receiver, dan notifikasi.

## Engine model

### LiteRT-LM

File `.litertlm` dijalankan dengan LiteRT-LM Android. Backend dapat AUTO, GPU, atau CPU. Kemampuan vision/audio/thinking/tools tergantung model.

### GGUF

File `.gguf` dijalankan dengan Kotlin-LlamaCpp/llama.cpp di CPU. Model vision membutuhkan `mmproj*.gguf` pasangan yang dicari di folder model yang sama.

## Data lokal

- Model: folder files aplikasi khusus model.
- Chat: SharedPreferences lokal.
- Workspace: `files/workspace/uploads` dan `files/workspace/generated`, dengan `metadata.json`.
- Settings/token: SharedPreferences lokal.

Token dan file pengguna tidak boleh dimasukkan ke source code atau repository.

## API dan tunnel

API server berjalan sebagai foreground service agar tetap hidup saat aplikasi di background. Satu generasi model dilindungi lock agar request API/UI tidak berjalan bersamaan pada engine yang sama.

Tunnel memakai SSH reverse forwarding melalui JSch ke Serveo atau localhost.run. LAN/tunnel mewajibkan API token.

## Batasan desain

- UI masih programatik dan `MainActivity.kt` besar; refactor bertahap ke komponen UI terpisah adalah pekerjaan masa depan.
- GGUF belum memakai GPU pada library saat ini.
- Model 32-bit tidak didukung untuk inference.
- Kualitas agent bergantung pada kemampuan tool calling dan reasoning model lokal yang dipilih.
