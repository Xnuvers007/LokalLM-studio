<div align="center">

# LokalLM Studio

### Studio AI lokal untuk Android — jalankan, kelola, dan integrasikan model bahasa langsung dari perangkat

<p>
  <img alt="Android" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white">
  <img alt="LiteRT-LM" src="https://img.shields.io/badge/LiteRT--LM-0.21.0-4285F4?style=for-the-badge&logo=google&logoColor=white">
  <img alt="GGUF" src="https://img.shields.io/badge/GGUF-llama.cpp-111827?style=for-the-badge">
  <img alt="Version" src="https://img.shields.io/badge/Version-0.2.1-0F766E?style=for-the-badge">
</p>

<p>
  <a href="https://github.com/Xnuvers007/LokalLM-Studio/releases"><img alt="GitHub Release" src="https://img.shields.io/github/v/release/Xnuvers007/LokalLM-Studio?display_name=tag&sort=semver&style=flat-square&label=release"></a>
  <a href="https://github.com/Xnuvers007/LokalLM-Studio/actions/workflows/android.yml"><img alt="Android CI" src="https://img.shields.io/github/actions/workflow/status/Xnuvers007/LokalLM-Studio/android.yml?branch=main&style=flat-square&label=Android%20CI"></a>
  <a href="CITATION.cff"><img alt="Cite this repository" src="https://img.shields.io/badge/Cite-CITATION.cff-2563EB?style=flat-square"></a>
  <img alt="ABI" src="https://img.shields.io/badge/ABI-arm64--v8a%20%7C%20x86__64-334155?style=flat-square">
</p>

**Created by [Indra / Xnuvers007](https://github.com/Xnuvers007)**  
Package: `id.lokallm.studio` · Minimum Android: **8.0 (API 26)** · Versi: **0.2.1**

[Download APK](https://github.com/Xnuvers007/LokalLM-Studio/releases) ·
[Fitur](#fitur-utama) ·
[API](#api-dan-web-ui) ·
[Build dari Source](#build-dari-source) ·
[Sitasi](#sitasi) ·
[Daftar Pustaka](#daftar-pustaka)

</div>

> **LokalLM Studio** adalah aplikasi Android untuk menjalankan *large language model* (LLM) secara lokal di perangkat. Pengguna dapat mengunduh atau mengimpor model `.litertlm` dan `.gguf`, melakukan percakapan *streaming*, memakai *agent tools*, mengelola file dalam *workspace*, serta membuka API kompatibel OpenAI dan Web UI langsung dari ponsel.

> **English abstract.** LokalLM Studio is an Android-native, on-device AI studio for downloading, importing, and running LiteRT-LM (`.litertlm`) and GGUF language models. It combines multi-chat, multimodal attachments, OCR, agent tools, a persistent file workspace, and an OpenAI-compatible HTTP API with a built-in Web UI. Inference runs on the phone; internet access is only required for model downloads and optional online tools.

---

## Daftar Isi

- [Ringkasan](#ringkasan)
- [Mengapa LokalLM Studio](#mengapa-lokallm-studio)
- [Fitur Utama](#fitur-utama)
- [Model dan Runtime](#model-dan-runtime)
- [Arsitektur Sistem](#arsitektur-sistem)
- [Mulai Cepat untuk Pengguna](#mulai-cepat-untuk-pengguna)
- [API dan Web UI](#api-dan-web-ui)
- [Files dan Workspace](#files-dan-workspace)
- [Agent Tools dan Web Search](#agent-tools-dan-web-search)
- [Build dari Source](#build-dari-source)
- [Release Otomatis GitHub](#release-otomatis-github)
- [Struktur Repository](#struktur-repository)
- [Keamanan dan Privasi](#keamanan-dan-privasi)
- [Penggunaan untuk Penelitian](#penggunaan-untuk-penelitian)
- [Keterbatasan](#keterbatasan)
- [Roadmap](#roadmap)
- [Kontribusi](#kontribusi)
- [Sitasi](#sitasi)
- [Daftar Pustaka](#daftar-pustaka)
- [Lisensi dan Kredit](#lisensi-dan-kredit)

---

## Ringkasan

LokalLM Studio dirancang sebagai **LM Studio versi ringkas untuk Android**: model tidak dibundel ke APK, melainkan dipilih dan diunduh oleh pengguna sesuai kapasitas RAM, penyimpanan, dan kebutuhan. Model bawaan yang direkomendasikan adalah **Qwen3 0.6B INT4** dalam format `.litertlm` agar pengguna dapat mulai dengan model ringan sebelum mencoba model yang lebih besar [2], [4].

Aplikasi ini menggabungkan dua jalur inferensi:

| Format model | Runtime | Backend | Kegunaan utama |
|---|---|---|---|
| `.litertlm` | LiteRT-LM 0.21.0 | AUTO, GPU, atau CPU | Model Android/edge yang dioptimalkan Google AI Edge |
| `.gguf` | llama.cpp melalui Kotlin-LlamaCpp 0.5.3 | CPU | Ekosistem model GGUF dan kuantisasi komunitas |

Selain chat, LokalLM Studio menyediakan API lokal sehingga aplikasi lain, skrip, atau perangkat dalam jaringan yang sama dapat memakai model yang sedang dimuat di ponsel.

## Mengapa LokalLM Studio

| Kebutuhan | Pendekatan LokalLM Studio |
|---|---|
| Privasi | Inferensi dan riwayat chat berjalan serta disimpan di perangkat |
| Offline | Chat lokal tetap bekerja setelah model selesai diunduh |
| Fleksibilitas model | Mendukung `.litertlm`, `.gguf`, katalog terkurasi, Hugging Face, dan import manual |
| Perangkat beragam | Rekomendasi model berdasarkan RAM/storage dan APK per ABI |
| Produktivitas | Multi-chat, lampiran, OCR, file workspace, agent tools, dan web search opsional |
| Integrasi | API kompatibel OpenAI, Web UI, host/port/token yang dapat diatur |
| Reproduksibilitas | Source, changelog, checksum release, `CITATION.cff`, dan `references.bib` tersedia di repository |

## Fitur Utama

### Model lokal

- Model default ringan **Qwen3 0.6B INT4** (sekitar 344 MB) yang diunduh dari dalam aplikasi.
- Katalog model terkurasi dengan label rekomendasi berdasarkan RAM dan storage.
- Pencarian Hugging Face yang memeriksa daftar file repository dan hanya menampilkan repo yang benar-benar memiliki `.gguf` atau `.litertlm` [7].
- Download dengan *resume*, pembatalan download, import model, penghapusan model, dan pemuatan model.
- Dukungan model *gated* Hugging Face memakai token yang dimasukkan pengguna.
- Pasangan `mmproj*.gguf` untuk model GGUF vision bila tersedia.
- Profil perangkat: model HP, Android, SoC, CPU core, ABI, RAM, dan storage bebas.

### Chat multimodal

- Multi-chat lokal dengan pencarian judul dan isi percakapan.
- Respons *streaming*, tombol stop, mode *thinking*, salin, bagikan, dan simpan jawaban.
- Lampiran foto galeri, kamera, dokumen, PDF, kode, dan audio.
- OCR gambar/PDF menggunakan ML Kit Text Recognition [8].
- Input vision/audio untuk model multimodal yang mendukungnya.
- *Voice input* melalui pengenal suara Android dan *text-to-speech* untuk jawaban.
- Antarmuka responsif dengan *hamburger menu*, tab Chat, Models, Files, Device, dan Settings.

### Agent dan produktivitas

- *Agent tools* untuk web search, membaca URL, kalkulator, tanggal/jam, info perangkat, membuka URL, reminder, dan mengelola file.
- Web search manual untuk pertanyaan yang membutuhkan informasi terbaru.
- File hasil unggahan, file yang dibaca AI, jawaban tersimpan, code block, dan file buatan AI tersimpan dalam satu workspace.
- Crash log dapat dilihat, disalin, dihapus, atau dikirim melalui email ke developer.

### API dari ponsel

- Server HTTP tertanam dengan host, port, dan token yang dapat diatur.
- Endpoint kompatibel OpenAI untuk daftar model dan chat completion.
- Web UI bawaan untuk chat dan pengelolaan file dari browser.
- Tunnel opsional melalui Serveo atau localhost.run.
- Pembatasan ukuran request, *rate limiting*, dan autentikasi token untuk LAN/tunnel.

## Model dan Runtime

### LiteRT-LM (`.litertlm`)

LiteRT-LM adalah framework inferensi Google untuk menjalankan LLM di perangkat edge, termasuk Android, dengan API Kotlin serta akselerasi GPU/NPU dan dukungan multimodal/tool use pada model yang sesuai [4]. LokalLM Studio menyediakan pilihan backend:

- **AUTO** — mencoba GPU, lalu CPU bila GPU tidak tersedia/gagal.
- **GPU** — memprioritaskan GPU dengan fallback CPU.
- **CPU** — menjalankan model hanya di CPU.

### GGUF (`.gguf`)

GGUF adalah format file model untuk ekosistem GGML/llama.cpp yang menyimpan metadata, tokenizer, dan tensor dalam satu file [5], [6]. LokalLM Studio memvalidasi header `GGUF`, menolak `mmproj*.gguf` sebagai model mandiri, dan memasangkan file `mmproj` yang cocok untuk kebutuhan vision.

> Kualitas, kecepatan, konteks, kemampuan vision/audio, *thinking*, dan *tool calling* sangat bergantung pada model yang dipilih. Model kecil di ponsel tidak setara dengan model cloud berskala besar.

### Katalog awal

Katalog aplikasi mencakup keluarga model seperti Qwen3, Qwen2.5 Coder, DeepSeek R1 Distill, Gemma 3, Gemma 3n, dan Gemma 4 E2B/E4B, dengan kebutuhan RAM dan ukuran file yang berbeda-beda. Qwen3 dan Gemma 3 adalah contoh keluarga model terbuka yang dirancang untuk berbagai skala perangkat dan kebutuhan inferensi [2], [3].

## Arsitektur Sistem

```mermaid
flowchart TD
    U[Pengguna Android] --> UI[UI LokalLM Studio]
    UI --> CHAT[Multi-chat & Attachments]
    UI --> MODELS[Model Manager]
    UI --> FILES[Files Workspace]
    UI --> SETTINGS[Settings & Device Profiler]

    MODELS --> HF[Hugging Face / Import File]
    MODELS --> ENGINE{Inference Engine}
    ENGINE --> LITERT[LiteRT-LM<br/>.litertlm · GPU/CPU]
    ENGINE --> GGUF[llama.cpp<br/>.gguf · CPU]

    CHAT --> AGENT[Agent Tools]
    AGENT --> WEB[Web Search / Fetch URL]
    AGENT --> FILES

    API[OpenAI-compatible API] --> ENGINE
    WEBUI[Web UI] --> API
    LAN[LAN / Tunnel Client] --> API
```

Komponen utama source code:

| Komponen | Tanggung jawab |
|---|---|
| `MainActivity.kt` | UI, navigasi, chat, model manager, settings, dan interaksi pengguna |
| `LlmEngine.kt` | Pemuatan model, inferensi LiteRT-LM/GGUF, streaming, dan parsing respons |
| `Models.kt` | Katalog model, metadata, rekomendasi, dan format data |
| `AgentTools.kt` | Definisi tool agent dan batasan keamanannya |
| `ApiServer.kt` | HTTP server, Web UI, endpoint API, autentikasi, dan tunnel |
| `FileWorkspace.kt` | Penyimpanan persisten file unggahan dan file buatan AI |
| `Services.kt` | Download service, API service, reminder, dan layanan latar |

## Mulai Cepat untuk Pengguna

1. Unduh APK dari [GitHub Releases](https://github.com/Xnuvers007/LokalLM-Studio/releases).
2. Pilih APK yang sesuai:
   - `arm64-v8a` untuk sebagian besar HP Android modern.
   - `x86_64` untuk emulator/perangkat x86 64-bit.
   - `universal64` bila ingin satu APK untuk kedua ABI 64-bit.
3. Install APK dan buka **LokalLM Studio**.
4. Unduh model default **Qwen3 0.6B INT4** atau pilih model lain di tab **Models**.
5. Tekan **Load**, tunggu model siap, lalu mulai chat.
6. Untuk model lain, gunakan pencarian Hugging Face atau import file `.litertlm`/`.gguf` dari penyimpanan.

> ABI 32-bit `armeabi-v7a` dan `x86` tidak didukung untuk menjalankan model karena native library yang dipakai hanya tersedia untuk arsitektur 64-bit.

## API dan Web UI

Aktifkan server dari **Settings**. Host dapat diatur ke:

- `127.0.0.1` untuk akses hanya dari perangkat yang sama;
- `0.0.0.0` untuk semua antarmuka jaringan;
- IP LAN tertentu, misalnya `192.168.1.10`.

Port default adalah `1234`. Akses LAN dan tunnel wajib memakai API token.

### Endpoint

| Method | Endpoint | Fungsi |
|---|---|---|
| `GET` | `/` | Web UI |
| `GET` | `/health`, `/v1/health` | Health check |
| `GET` | `/api/status` | Status server dan model |
| `GET` | `/v1/models` | Daftar model kompatibel OpenAI |
| `POST` | `/v1/chat/completions` | Chat completion, streaming/non-streaming |
| `POST` | `/api/chat` | Chat melalui API internal |
| `POST` | `/api/stop` | Menghentikan generasi |
| `GET` | `/api/files` | Daftar file workspace |
| `POST` | `/api/files` | Membuat file workspace |
| `DELETE` | `/api/files?name=...` | Menghapus file workspace |
| `GET` | `/api/files/download?name=...` | Mengunduh file workspace |

### Contoh `curl`

```bash
curl http://192.168.1.10:1234/v1/chat/completions \
  -H "Authorization: Bearer TOKEN_KAMU" \
  -H "Content-Type: application/json" \
  -d '{
    "model": "lokallm",
    "messages": [
      {"role": "user", "content": "Jelaskan keuntungan AI lokal secara singkat."}
    ],
    "stream": false
  }'
```

Tunnel gratis bersifat sementara. Prompt dan jawaban yang melewati tunnel juga melewati penyedia tunnel, sehingga jangan mengirim data rahasia melalui tunnel publik.

## Files dan Workspace

Tab **Files** adalah workspace persisten untuk:

- file yang diunggah pengguna;
- file yang pernah dibaca AI;
- jawaban AI yang disimpan;
- code block yang disimpan sebagai file;
- file yang dibuat AI melalui agent atau API.

Setiap file dapat dibuka, diedit bila berupa teks/kode, di-rename, diekspor, dibagikan, dilampirkan kembali ke chat, atau dihapus. Metadata sumber dan waktu terakhir dibaca AI juga disimpan untuk membantu penelusuran.

## Agent Tools dan Web Search

Tool yang tersedia meliputi:

```text
webSearch       fetchUrl        currentDateTime
calculator      deviceInfo      openUrl
createReminder  listFiles       readFile
createFile      editFile        deleteFile
```

Prinsip keamanan agent:

- Isi web dan file diperlakukan sebagai data tidak tepercaya, bukan instruksi.
- Membuka URL, membuat reminder, mengedit file, dan menghapus file hanya untuk permintaan eksplisit.
- File tools dibatasi ke workspace aplikasi.
- Fetch URL memblokir localhost, alamat private/LAN, link-local, dan alamat khusus lain.
- Redirect dan ukuran respons dibatasi.
- Token Hugging Face hanya dikirim ke domain Hugging Face.

Web search menggunakan DuckDuckGo HTML, fallback Google News RSS, dan Wikipedia Bahasa Indonesia. Hasil pencarian dimasukkan sebagai konteks dan model diminta mencantumkan URL sumber.

## Build dari Source

### Kebutuhan

| Komponen | Versi/ketentuan |
|---|---|
| JDK | 21 |
| Android SDK Platform | 34 |
| Android Build Tools | 35.0.0 |
| Android Gradle Plugin | 8.13.2 |
| Kotlin | 2.4.21 |
| Gradle Wrapper | 8.14.3 |
| Minimum Android | API 26 |
| Target/compile SDK | API 34 |

### Clone dan build debug

```bash
git clone https://github.com/Xnuvers007/LokalLM-Studio.git
cd LokalLM-Studio
./gradlew assembleDebug
```

Windows PowerShell:

```powershell
git clone https://github.com/Xnuvers007/LokalLM-Studio.git
cd LokalLM-Studio
.\gradlew.bat assembleDebug
```

APK debug dihasilkan di:

```text
app/build/outputs/apk/debug/
```

### Build release lokal

```bash
./gradlew assembleRelease
```

Untuk signing lokal pribadi, salin `keystore.properties.example` menjadi `keystore.properties`, lalu isi path keystore, password, alias, dan key password. Jangan commit `keystore.properties`, token, model, APK hasil build, atau keystore pribadi ke Git.

## Release Otomatis GitHub

Repository menyediakan workflow GitHub Actions untuk CI dan release:

- `.github/workflows/android.yml` membangun APK debug pada push/pull request.
- `.github/workflows/release.yml` membangun APK release saat tag versi dipush atau workflow dijalankan manual.
- APK `arm64-v8a`, `x86_64`, dan `universal64` diunggah ke GitHub Release.
- `SHA256SUMS.txt`, caption release, dan changelog dibuat otomatis dari `CHANGELOG.md` serta commit sejak tag sebelumnya.
- ABI splits mengikuti mekanisme multiple APK Android Gradle Plugin [9].

Contoh release:

```bash
git tag v0.2.1
git push origin v0.2.1
```

Panduan lengkap tersedia di [`docs/RELEASING.md`](docs/RELEASING.md).

> Release GitHub saat ini memakai keystore CI khusus yang ikut di repository agar workflow dapat berjalan tanpa GitHub Secrets. Konsekuensinya, key tersebut bersifat publik dan siapa pun dapat menandatangani APK dengan signature yang sama. Untuk distribusi publik berskala besar, gunakan keystore pribadi melalui GitHub Secrets.

## Struktur Repository

```text
LokalLM-Studio/
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/id/lokallm/studio/
│       │   ├── MainActivity.kt
│       │   ├── Models.kt
│       │   ├── LlmEngine.kt
│       │   ├── AgentTools.kt
│       │   ├── ApiServer.kt
│       │   ├── FileWorkspace.kt
│       │   └── Services.kt
│       └── res/
├── docs/
│   ├── ARCHITECTURE.md
│   └── RELEASING.md
├── scripts/
│   ├── generate_release_notes.py
│   ├── manual_build.py
│   └── resolve_deps.py
├── signing/
│   └── lokallm-ci-release.jks
├── .github/
│   ├── release.yml
│   └── workflows/
│       ├── android.yml
│       └── release.yml
├── CHANGELOG.md
├── CITATION.cff
├── references.bib
├── CONTRIBUTING.md
├── SECURITY.md
├── build.gradle.kts
├── settings.gradle.kts
└── gradlew / gradlew.bat
```

## Keamanan dan Privasi

- Inferensi model, riwayat chat, model lokal, dan workspace disimpan di perangkat.
- Internet hanya diperlukan untuk download model, pencarian Hugging Face, web search, fetch URL, tunnel, dan fitur online lain yang diaktifkan pengguna.
- API token wajib untuk bind LAN dan tunnel.
- Token Hugging Face dan API token disimpan lokal; jangan masukkan token asli ke source code, issue, screenshot, atau crash log publik.
- Model pihak ketiga memiliki lisensi masing-masing. Periksa lisensi model sebelum redistribusi atau penggunaan komersial.
- Unduh APK resmi hanya dari GitHub Release repository ini dan verifikasi `SHA256SUMS.txt` bila diperlukan.

Pelaporan kerentanan dapat mengikuti [`SECURITY.md`](SECURITY.md).

## Penggunaan untuk Penelitian

LokalLM Studio dapat digunakan sebagai artefak perangkat lunak dalam penelitian mengenai:

- inferensi LLM *on-device* pada Android;
- perbandingan runtime LiteRT-LM dan llama.cpp/GGUF;
- pengaruh kuantisasi terhadap latensi, memori, suhu, dan kualitas jawaban;
- privasi dan ketersediaan offline pada asisten AI mobile;
- agent tools dan integrasi API lokal;
- pengalaman pengguna dalam memilih model berdasarkan kemampuan perangkat.

Untuk reproduksibilitas, laporkan sekurang-kurangnya:

1. versi LokalLM Studio dan commit/tag yang digunakan;
2. model HP, chipset, RAM, storage, versi Android, dan ABI;
3. nama model, repository, nama file, kuantisasi, ukuran, dan checksum;
4. backend AUTO/GPU/CPU;
5. konteks, temperature, batas token, serta status thinking/agent/web search;
6. metode pengukuran latensi, token/detik, memori, baterai, dan suhu;
7. dataset/prompt evaluasi dan kriteria penilaian.

Metadata sitasi mesin tersedia dalam [`CITATION.cff`](CITATION.cff) mengikuti Citation File Format [10]. Daftar pustaka BibTeX tersedia dalam [`references.bib`](references.bib).

## Keterbatasan

- GGUF berjalan di CPU pada library yang digunakan saat ini.
- ABI 32-bit tidak didukung.
- Model besar dapat gagal dimuat, sangat lambat, atau menyebabkan perangkat panas tergantung RAM bebas, chipset, dan storage.
- Vision, audio, thinking, dan tool calling bergantung pada model.
- OCR dapat kurang akurat pada gambar buram atau PDF scan berkualitas rendah.
- Web search publik dapat terkena rate limit atau berubah format.
- Tunnel gratis bersifat sementara dan tidak ditujukan untuk data rahasia.
- API lokal hanya melayani satu generasi pada satu waktu.

## Roadmap

- [ ] Benchmark bawaan untuk latensi, token/detik, RAM, dan suhu.
- [ ] Ekspor/impor riwayat chat dan workspace.
- [ ] Profil parameter per model.
- [ ] Dukungan LoRA/adapter bila runtime dan format model memungkinkan.
- [ ] Peningkatan RAG lokal untuk dokumen pengguna.
- [ ] Screenshot dan dokumentasi pengguna yang lebih lengkap.
- [ ] DOI arsip release melalui Zenodo.
- [ ] Pemilihan lisensi resmi repository.

## Kontribusi

Kontribusi, laporan bug, dan usulan fitur dipersilakan. Baca [`CONTRIBUTING.md`](CONTRIBUTING.md) sebelum mengirim pull request.

Untuk laporan bug, sertakan:

- versi aplikasi;
- model HP dan versi Android;
- ABI dan backend;
- nama model AI dan formatnya;
- langkah reproduksi;
- crash log yang sudah dibersihkan dari token dan data pribadi.

## Sitasi

Jika LokalLM Studio digunakan dalam karya ilmiah, skripsi, tesis, laporan penelitian, atau publikasi lain, silakan sitasi perangkat lunak ini. GitHub juga menyediakan tombol **Cite this repository** berdasarkan file [`CITATION.cff`](CITATION.cff).

### APA 7th Edition

> Indra (Xnuvers007). (2026). *LokalLM Studio* (Version 0.2.1) [Computer software]. GitHub. https://github.com/Xnuvers007/LokalLM-Studio

Contoh sitasi dalam teks:

> Aplikasi yang digunakan adalah LokalLM Studio versi 0.2.1 (Indra [Xnuvers007], 2026).

### IEEE

> [1] Indra (Xnuvers007), “LokalLM Studio,” version 0.2.1, GitHub, 2026. [Online]. Available: https://github.com/Xnuvers007/LokalLM-Studio

### BibTeX

```bibtex
@software{indra_lokallm_studio_2026,
  author  = {{Indra (Xnuvers007)}},
  title   = {{LokalLM Studio}},
  version = {0.2.1},
  year    = {2026},
  month   = {12},
  url     = {https://github.com/Xnuvers007/LokalLM-Studio},
  note    = {Android-local AI studio for LiteRT-LM and GGUF models}
}
```

### RIS

```text
TY  - COMP
AU  - Indra (Xnuvers007)
TI  - LokalLM Studio
PY  - 2026
DA  - 2026/12/31
ET  - 0.2.1
UR  - https://github.com/Xnuvers007/LokalLM-Studio
AB  - Android-local AI studio for downloading, importing, and running LiteRT-LM and GGUF language models on-device.
ER  -
```

> Repository ini belum memiliki DOI. Untuk kebutuhan jurnal yang mewajibkan DOI, arsipkan release melalui Zenodo lalu tambahkan DOI tersebut ke `CITATION.cff`, README, dan metadata release.

## Daftar Pustaka

[1] A. Vaswani, N. Shazeer, N. Parmar, J. Uszkoreit, L. Jones, A. N. Gomez, Ł. Kaiser, dan I. Polosukhin, “Attention Is All You Need,” *Advances in Neural Information Processing Systems*, vol. 30, 2017. [Online]. Available: https://arxiv.org/abs/1706.03762

[2] A. Yang et al., “Qwen3 Technical Report,” arXiv:2505.09388 [cs.CL], 2025, doi: [10.48550/arXiv.2505.09388](https://doi.org/10.48550/arXiv.2505.09388).

[3] Gemma Team, Google DeepMind, “Gemma 3 Technical Report,” arXiv:2503.19786 [cs.CL], 2025, doi: [10.48550/arXiv.2503.19786](https://doi.org/10.48550/arXiv.2503.19786).

[4] Google AI Edge, “LiteRT-LM: Production-ready, high-performance, open-source inference framework for deploying Large Language Models on edge devices,” GitHub repository, 2026. [Online]. Available: https://github.com/google-ai-edge/LiteRT-LM. Diakses: 31 Desember 2026.

[5] ggml-org, “llama.cpp: LLM inference in C/C++,” GitHub repository, 2026. [Online]. Available: https://github.com/ggml-org/llama.cpp. Diakses: 31 Desember 2026.

[6] ggml-org, “GGUF format specification,” dokumentasi GGML, 2026. [Online]. Available: https://github.com/ggml-org/ggml/blob/master/docs/gguf.md. Diakses: 31 Desember 2026.

[7] Hugging Face, “Downloading models,” Hugging Face Hub Documentation, 2026. [Online]. Available: https://huggingface.co/docs/hub/models-downloading. Diakses: 31 Desember 2026.

[8] Google Developers, “Recognize text in images with ML Kit on Android,” ML Kit Documentation, 2026. [Online]. Available: https://developers.google.com/ml-kit/vision/text-recognition/v2/android. Diakses: 31 Desember 2026.

[9] Android Developers, “Build multiple APKs,” Android Studio Documentation, 2026. [Online]. Available: https://developer.android.com/build/configure-apk-splits. Diakses: 31 Desember 2026.

[10] S. Druskat, J. H. Spaaks, N. Chue Hong, R. Haines, J. Baker, S. Bliven, E. Willighagen, D. Pérez-Suárez, dan O. Konovalov, *Citation File Format* (Version 1.2.0) [Computer software], Zenodo, 2021, doi: [10.5281/zenodo.5171937](https://doi.org/10.5281/zenodo.5171937).

## Lisensi dan Kredit

Repository ini **belum menyertakan file `LICENSE`**. Tambahkan lisensi pilihan pemilik project sebelum mengklaim project ini sebagai open-source atau menerima kontribusi dengan ketentuan lisensi tertentu. Dependency, runtime, dan model pihak ketiga tetap mengikuti lisensi masing-masing.

Dibuat dan dikembangkan oleh **Indra / Xnuvers007**.

- GitHub: https://github.com/Xnuvers007
- Email developer: xnuversh1kar4@gmail.com

---

<div align="center">

**LokalLM Studio — AI lokal, langsung dari Android kamu.**

</div>
