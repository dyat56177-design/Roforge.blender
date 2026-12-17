# Kontribusi
- Jalankan `bash scripts/test-core.sh` sebelum mengirim perubahan; setiap operasi engine baru disertai test.
- Logika masuk modul Kotlin murni; `app` hanya UI dan rendering.
- Tidak ada tombol tanpa fungsi. Fitur yang belum ada ditandai "Coming soon".
- Jangan commit credential, keystore, atau aset tanpa lisensi yang sesuai.
- Perubahan format project harus menaikkan `ProjectCodec.VERSION` dan tetap bisa membaca versi lama.
