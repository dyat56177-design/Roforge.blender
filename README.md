# RoboForge 3D

Studio 3D untuk Android, ditujukan untuk membuat aset Roblox. Bukan produk resmi Roblox Corporation.

**Versi 0.1.0 (Phase 1).** Modeling lanjutan, rigging, animasi, MCP, dan AI belum ada. Rinciannya di [FEATURE_REPORT](docs/FEATURE_REPORT.md).

## Yang sudah ada
- 8 primitive berparameter: cube, sphere, cylinder, cone, plane, torus, icosphere, capsule.
- Viewport OpenGL ES 3: orbit, geser, cubit-zoom, pilih dengan ketuk, kamera depan/kanan/atas, ortografik.
- Gizmo move/rotate/scale, sumbu global/lokal, snap, input angka.
- Daftar objek, ganti nama, duplikat, hapus, sembunyikan, warna, shading flat/smooth, pivot.
- Undo/redo, simpan, simpan sebagai, autosave, recovery, impor/ekspor file project `.rforge`.
- Ekspor OBJ (satuan stud, Y ke atas) dengan peringatan batas 20.000 triangle per mesh.

## Mendapatkan APK dari HP
Ikuti [docs/PANDUAN_HP.md](docs/PANDUAN_HP.md).

## Build di komputer
```
bash ./gradlew test
bash ./gradlew :app:assembleDebug
```
Perlu JDK 17 atau lebih baru, Android SDK 35, dan internet untuk mengunduh dependency.

## Kontrol viewport
| Gerakan | Fungsi |
|---|---|
| Ketuk | Pilih objek |
| Geser satu jari | Putar kamera |
| Geser gizmo | Transform objek terpilih |
| Geser / cubit dua jari | Pan / zoom |

Dokumen lain: [Arsitektur](docs/ARCHITECTURE.md) · [Roadmap](DEVELOPMENT_ROADMAP.md) · [Status](DEVELOPMENT_STATUS.md) · [Laporan test](docs/TEST_REPORT.md)
