# Status pengembangan (2026-12-17)

**Cara melanjutkan di chat baru:** lampirkan file ini DAN ZIP terbaru (file ini saja tidak memuat kode), lalu tulis "Lanjutkan".

## Posisi
Phase 1 selesai ditulis, versi 0.1.0. **Belum pernah dibuild dengan Android SDK dan belum dijalankan di perangkat.**

## Langkah berikutnya
1. Pengguna menjalankan build GitHub Actions (docs/PANDUAN_HP.md) dan melaporkan error atau bug.
2. Perbaiki hasil uji perangkat.
3. Phase 2: mode edit, seleksi vertex/edge/face di `engine/mesh` + `engine/editor`; mulai dari extrude, inset, subdivide, merge.

## File selesai
- Build: `settings.gradle.kts`, `build.gradle.kts`, `gradle/`, `gradlew*`, `*/build.gradle.kts`
- `core/math`: Vec3, Mat4 · `core/json`: Json
- `engine/mesh`: Mesh, MeshReport, Primitives
- `engine/scene`: Scene, OrbitCamera, WorldBounds
- `engine/editor`: Editor, Gizmo, ViewportController, GestureInterpreter
- `core/project`: Project, ProjectCodec, ProjectRepository, ObjExporter
- `app`: MainActivity, AppViewModel, Settings, render/{SceneRenderer, ViewportView, GpuBuffers, Shaders},
  ui/{RoboForgeApp, HomeScreen, SettingsScreen, WorkspaceScreen, Panels, Components, Theme, Icons}
- Test: satu file per modul murni (51 test) · CI: `.github/workflows/android.yml`, `docs/build-from-zip.yml`

## Bug dan keterbatasan yang diketahui
- Lapisan Android hanya diperiksa terhadap stub API, jadi build pertama bisa gagal.
- APK debug berganti kunci setiap build: harus uninstall (project hilang jika tidak diekspor). Perlu kunci tetap lewat GitHub Secret.
- Daftar objek datar, belum ada parent-child.
- Perubahan kamera saja tidak menandai project berubah.
- Recovery baru ditawarkan saat project tersebut dibuka.
- Setiap penyimpanan membaca ulang file lama; perlu dioptimalkan sebelum mesh besar.
- Riwayat undo hilang saat aplikasi ditutup.
- Pivot hanya ke tengah atau dasar; snap hanya kelipatan (belum snap ke vertex).
- UI berbahasa Inggris.

## Keputusan yang bisa diubah pengguna
- Lisensi MIT.
- `applicationId` = `com.roboforge.app`.

Arsitektur dan dependency: docs/ARCHITECTURE.md.

## Verifikasi tanpa Android SDK
Modul murni dikompilasi dan dites dengan compiler Kotlin 2.0.21 bawaan Gradle. `app/` diperiksa tipenya terhadap
stub API Android/Compose buatan sendiri. Shader dikompilasi di WebGL2.
