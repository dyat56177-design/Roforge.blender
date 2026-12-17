# Arsitektur dan kelayakan

## Modul
```
core/math      vektor, matriks, ray                      (Kotlin murni)
core/json      parser dan writer JSON                    (Kotlin murni)
engine/mesh    mesh poligon, primitive, validasi         (Kotlin murni)
engine/scene   objek, transform, kamera, picking         (Kotlin murni)
engine/editor  undo/redo, gizmo, gesture sentuh          (Kotlin murni)
core/project   format project, penyimpanan, ekspor OBJ   (Kotlin murni)
app            Compose UI, renderer OpenGL ES 3          (Android)
```
Semua logika ada di modul murni agar bisa dites tanpa perangkat. Test ada di `src/test` tiap modul.
Folder `features/`, `integrations/`, dan `mcp/` dibuat saat ada isinya (Phase 6 ke atas).

## Keputusan
- **Mesh n-gon immutable.** Operasi menghasilkan mesh baru, sehingga riwayat undo berbagi geometri. Ini fondasi Edit Mode di Phase 2.
- **OpenGL ES 3 langsung, bukan Filament.** Cukup untuk solid, wireframe, dan gizmo. Filament dinilai ulang di Phase 3 (PBR).
- **File, bukan Room.** Satu folder per project, tulis atomik, `project.bak`, `autosave.json`. Room/DataStore menyusul jika dibutuhkan.
- **JSON sendiri.** Tanpa dependency; input diperlakukan tidak tepercaya (batas kedalaman, jumlah objek, validasi indeks).
- **Format berversi** (`version: 1`). Versi lebih baru ditolak dengan pesan jelas.
- **Konvensi Roblox:** 1 unit = 1 stud, Y ke atas, rotasi Z→X→Y seperti Orientation.
- **Tanpa izin Android.** Akses file hanya lewat pemilih file sistem.

## Dependency
AGP 8.7.3 · Gradle 8.14.3 · Kotlin 2.0.21 · Compose BOM 2024.12.01 · activity-compose 1.9.3 · lifecycle 2.8.7 ·
core-ktx 1.15.0 · coroutines 1.9.0 · JUnit 4.13.2. minSdk 26, targetSdk 35.

## Analisis kelayakan spesifikasi
| Bagian | Penilaian |
|---|---|
| Modeling: extrude, inset, subdivide, mirror, merge | Layak. |
| Bevel dan loop cut | Layak, tapi sulit. Versi awal dibatasi pada topologi quad yang rapi. |
| Texture painting, weight painting | Layak; butuh UV dan pengelolaan memori tekstur yang hati-hati. |
| Rigging dan auto-rig | Layak berbasis template (R6/R15). Auto-rig untuk bentuk sembarang hanya perkiraan dan perlu koreksi manual. |
| GLB/glTF | Jalur utama untuk rig dan animasi. |
| FBX | Tidak dijanjikan. SDK resmi tidak cocok untuk Android; penulis FBX sendiri mahal dan rawan salah. |
| MCP Client | Layak lewat Streamable HTTP. stdio umumnya tidak realistis di Android. |
| MCP Server di HP | Layak di LAN dengan token, selama aplikasi aktif. Custom connector claude.ai dipanggil dari server Anthropic sehingga tidak menjangkau alamat LAN; perlu klien di jaringan yang sama atau tunnel HTTPS. |
| AI Builder | Layak. Perlu API key milik pengguna; biaya API terpisah dari paket langganan chat. |
| Seluruh aplikasi dalam satu percakapan | Tidak realistis. Dikerjakan per phase, masing-masing bisa butuh beberapa sesi. |
