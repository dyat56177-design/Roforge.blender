# Laporan pengujian (2026-12-17)

## Unit test: 51 lulus, 0 gagal
| Modul | Test | Cakupan |
|---|---|---|
| core/math | 4 | inverse, Euler bolak-balik, arah rotasi |
| core/json | 5 | bolak-balik, penolakan input rusak |
| engine/mesh | 10 | 8 primitive: tertutup, arah face, Euler characteristic, ukuran, parameter ekstrem, raycast |
| engine/scene | 4 | kamera, picking, nama unik, bounds |
| engine/editor | 15 | undo/redo, gesture, pivot, gizmo move/rotate/scale, tap, pinch |
| core/project | 13 | simpan/muat, autosave, backup saat file rusak, impor, path traversal, ekspor OBJ |

Dijalankan dengan JUnit 4 dan compiler Kotlin 2.0.21, bukan lewat `./gradlew test` (plugin Gradle tidak bisa diunduh).

## Pemeriksaan lain
- Kode `app/`: lolos pemeriksaan tipe terhadap **stub** API Android/Compose. Ini tidak membuktikan tanda tangan library asli cocok.
- Shader vertex dan fragment: kompilasi dan link berhasil di WebGL2 (GLSL ES 3.00).
- YAML workflow: valid secara sintaks; belum pernah dijalankan di GitHub.

## Belum diuji
Build Gradle/APK, Android Lint, tampilan UI, rendering di GPU ponsel, sentuhan di perangkat, pemilih file.

## Daftar uji manual setelah APK terpasang
1. Buat project; kubus terlihat.
2. Ketuk objek; geser panah X; Undo.
3. Cubit untuk zoom; putar ke landscape.
4. Tambah semua primitive; ubah parameternya.
5. Tutup paksa setelah mengedit; buka project; pilih Recover.
6. Ekspor OBJ dan impor ke Roblox Studio.
