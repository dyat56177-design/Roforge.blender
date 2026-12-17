# Panduan dari HP Android: dari ZIP sampai APK

Build dijalankan oleh GitHub Actions, jadi HP tidak perlu Android SDK. Gunakan browser (bukan aplikasi GitHub). Jika tombol tidak muncul, aktifkan "Situs desktop".

## 1. Buat repository
Di github.com buat repository baru bernama `roboforge-3d`, centang "Add a README file".

## 2. Unggah ZIP
`Add file` → `Upload files` → pilih `RoboForge3D-Complete-Project.zip` → `Commit changes`. Jangan diekstrak.

## 3. Buat satu file workflow
`Add file` → `Create new file`. Ketik nama file persis:

```
.github/workflows/build-from-zip.yml
```

Tempel seluruh isi file `build-from-zip.yml` (dikirim terpisah, juga ada di `docs/`), lalu `Commit changes`.

## 4. Tunggu build
Buka tab `Actions`, pilih run "Build APK from ZIP", tunggu sampai selesai.

## 5. Pasang APK
Di halaman run, bagian `Artifacts`, unduh `RoboForge3D-debug.apk`, buka, lalu izinkan pemasangan dari sumber tersebut.

## Kalau build merah
Buka langkah yang gagal, salin pesan errornya (bagian yang diawali `e:` atau `FAILED`), lalu kirim ke Claude bersama ZIP dan `DEVELOPMENT_STATUS.md`.

## PENTING sebelum memperbarui APK
Setiap build memakai kunci debug baru, sehingga Android menolak menimpa versi lama. Sebelum uninstall:
**ekspor semua project** (menu ⋮ pada project → Export project file). Uninstall menghapus semua project di aplikasi.

## Mengimpor OBJ ke Roblox Studio
Roblox Studio berjalan di komputer. Pindahkan file `.obj`, gunakan 3D Importer, dan set satuan file ke **Stud**.
Warna objek belum ikut diekspor.

## Code On The Go
Belum pernah diuji untuk project ini. Jalur yang disarankan adalah GitHub Actions.
