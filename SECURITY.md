# Security Policy

## Melaporkan masalah keamanan

Kirim laporan ke **xnuversh1kar4@gmail.com** dengan subjek:

```text
[LokalLM Studio Security] Judul singkat
```

Sertakan versi aplikasi, perangkat/Android, langkah reproduksi, dampak, dan bukti yang relevan. Hapus API token, Hugging Face token, password, cookie, session, dan data pribadi dari laporan/log.

Jangan membuka issue publik untuk kerentanan yang dapat mengekspos token, file pengguna, API lokal, atau tunnel sebelum ada perbaikan.

## Area yang perlu perhatian khusus

- API server dan Web UI yang dibind ke LAN/tunnel.
- SSH tunnel Serveo/localhost.run.
- Agent tools yang membaca, membuat, mengedit, atau menghapus file workspace.
- Fetch URL dan web search yang harus tetap memblokir jaringan private/LAN.
- Import/download model dan file dari sumber tidak tepercaya.
- Crash log dan email developer yang tidak boleh membocorkan token/data pribadi.
