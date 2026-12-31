# Cara Release LokalLM Studio di GitHub

Workflow release sudah disiapkan di `.github/workflows/release.yml`.

Hasilnya mirip release VersSuite Mobile:

- APK **arm64-v8a** untuk HP Android modern.
- APK **x86_64** untuk emulator/Chromebook.
- APK **universal64** berisi arm64-v8a + x86_64.
- `SHA256SUMS.txt`.
- Caption release otomatis berisi tabel download, ukuran APK, checksum SHA-256, changelog dari `CHANGELOG.md`, daftar commit sejak tag sebelumnya, Quick Start, dan link Full Changelog.
- Semua APK otomatis diupload sebagai asset GitHub Release.

## 1. Signing tanpa GitHub Secrets

Sesuai pilihan pemilik project, workflow ini **tidak memakai GitHub Secrets**.

Signing memakai keystore CI khusus:

```text
signing/lokallm-ci-release.jks
```

Alias dan passwordnya sudah diisi langsung di `.github/workflows/release.yml`. Jadi setelah source dipush, release bisa langsung jalan tanpa setup secret.

Konsekuensi penting: karena keystore dan password ikut di repository, key ini bersifat publik. Siapa pun yang mengunduh repo dapat menandatangani APK lain dengan signature yang sama. Jangan memakai key ini untuk aplikasi lain, dan hanya unduh APK resmi dari GitHub Release pemilik project.

Keystore CI ini berbeda dari keystore APK LokalLM Studio v0.2.1 yang pernah dibagikan sebelum repository dibuat. Karena itu, APK release GitHub pertama mungkin tidak bisa install menimpa APK lama dan perlu uninstall dulu. Release GitHub berikutnya akan memakai key CI yang sama, jadi update antar-release GitHub tetap konsisten selama file keystore ini tidak diganti.

Jangan menghapus atau mengganti `signing/lokallm-ci-release.jks` setelah release pertama dipublikasikan. Kalau file itu diganti, signature berubah dan pengguna harus uninstall lagi.

## 2. Release dengan tag

Pastikan `versionName` dan `versionCode` di `app/build.gradle.kts` sudah dinaikkan. Contoh versi `0.2.1`:

```bash
git add .
git commit -m "release: LokalLM Studio v0.2.1"
git tag v0.2.1
git push origin main
git push origin v0.2.1
```

Setelah tag ter-push:

1. Buka tab **Actions**.
2. Workflow **Build and Release APK** berjalan otomatis.
3. Workflow memvalidasi tag sama dengan `versionName`.
4. Workflow membaca keystore CI dari `signing/lokallm-ci-release.jks`.
5. Gradle membangun APK release arm64-v8a, x86_64, dan universal64.
6. `apksigner` memverifikasi signature setiap APK.
7. Workflow membuat `SHA256SUMS.txt`.
8. `scripts/generate_release_notes.py` membuat caption dan changelog otomatis.
9. APK dan checksum diupload ke GitHub Release dengan tag tersebut.

Kalau workflow dijalankan ulang untuk tag yang sama, asset dengan nama sama akan ditimpa dan caption dibuat ulang.

## 3. Release manual dari tab Actions

Buka:

```text
Actions > Build and Release APK > Run workflow
```

Isi:

- `version`: contoh `0.2.1`, tanpa huruf `v`.
- `version_code`: boleh dikosongkan untuk memakai nilai dari `app/build.gradle.kts`.
- `prerelease`: aktifkan jika ingin ditandai pre-release.
- `signing_mode`:
  - `public-ci` untuk release tanpa secret.
  - `debug-fallback` hanya untuk tes build/release. APK debug-signed signature-nya berbeda dan tidak boleh dianggap release resmi.

Jika tag `v<version>` belum ada, workflow manual akan membuat tag dan release dari commit yang sedang dipilih saat workflow dijalankan.

## 4. Changelog otomatis

Caption release mengambil dua sumber:

1. Section versi yang cocok dari `CHANGELOG.md`, misalnya `## 0.2.1`.
2. Commit non-merge sejak tag versi sebelumnya sampai commit release.

Agar changelog rapi, gunakan pesan commit yang jelas, misalnya:

```text
feat(chat): add attachment preview
fix(files): prevent OCR crash on camera photos
docs: update release instructions
```

Untuk release pertama, belum ada tag sebelumnya, jadi workflow menampilkan commit awal yang tersedia di repository.

File `.github/release.yml` juga disiapkan untuk kategori auto-generated release notes GitHub jika suatu saat release dibuat manual dari UI GitHub.

## 5. Workflow CI biasa

`.github/workflows/android.yml` berjalan saat push ke `main`/`master`, pull request, atau manual. Workflow ini membangun debug APK dan menguploadnya sebagai workflow artifact, bukan GitHub Release.

## 6. Troubleshooting

### Error keystore CI tidak ditemukan

Pastikan file berikut ikut ter-commit dan ter-push:

```text
signing/lokallm-ci-release.jks
```

File `.jks` lain tetap di-ignore, tetapi `.gitignore` memberi pengecualian khusus untuk keystore CI ini.

### Error tag tidak sama dengan versionName

Contoh tag `v0.2.2` tetapi `versionName` masih `0.2.1`. Naikkan `versionName` dan `versionCode`, commit, lalu buat tag baru. Jangan memindahkan tag release yang sudah dipublikasikan kecuali memang paham dampaknya.

### APK tidak bisa install menimpa versi lama

Penyebab paling umum adalah signature berbeda. Pastikan release memakai keystore dan alias yang sama dengan APK sebelumnya. Mode `debug-fallback` memang menghasilkan signature berbeda.

### Release tidak muncul

Periksa tab **Actions**. Jika build gagal, release tidak dibuat. Jika build berhasil tetapi publish gagal, APK dan `release-notes.md` masih tersedia sebagai workflow artifact pada run tersebut.
