# Offline Unlock — ASUS ZenFone Live ZA550KL

_Aplikasi Android dan alat host untuk membuat signature unlock
bootloader ZA550KL (MSM8917 dan MSM8937) **tanpa koneksi internet**.​_

**English summary:** Offline bootloader-unlock signature tool for the
ASUS ZenFone Live ZA550KL (MSM8917/MSM8937). The app generates and
locally verifies a 256-byte unlock signature bound to the device ISN,
then applies it through the device firmware's own `libunlock.so`.
On a stock, unrooted device the final property step is denied by
SELinux by design; see the limitations section in the packaged guide.

## Status dan batasan (baca dulu)

- **Uji perangkat nyata telah dilakukan pada Zenfone Live L1 (MSM8917)
  dan L2 (MSM8937).** Pada unit L2, penguji melaporkan unlock berhasil
  setelah menyelesaikan langkah terakhir melalui **Termux** pada
  perangkat yang sudah di-root (17 Desember 2026) — perangkat wajib
  sudah rooted dan Termux terpasang untuk tahap penyelesaian itu.
- Pembuatan signature dan verifikasi lokalnya **berhasil** dan telah
  diuji terhadap simulator persis dari perilaku `libunlock.so` asli.
- Pemeriksaan signature oleh library asli di perangkat juga berhasil.
- **Menyetel `sys.unlocked` pada perangkat stok tanpa root ditolak
  oleh sistem.** Keberhasilan akhir mensyaratkan konteks berizin
  (perangkat yang sudah di-root oleh metode pemilik sendiri,
  diselesaikan via Termux di perangkat; aplikasi ini tidak
  melakukan root dan tombol setprop bawaannya tidak memakai `su`).
- Membuka kunci bootloader bersifat permanen, dapat membatalkan
  garansi, dan menghapus data internal. Cadangkan data sebelum apa pun.
- Repository ini hanya berisi kode sumber, panduan, dan APK hasil
  build sendiri. **Tidak berisi firmware, APK resmi, maupun library
  proprietary** dari perangkat.

## Isi repository

| Path | Isi |
| --- | --- |
| `offline-unlock/` | Kode aplikasi Android + alat host Python + tes |
| `offline-unlock/android/` | Aplikasi Java (minSdk 23), skrip build macOS/Linux & Windows |
| `paket-publik-za550kl-offline-unlock/` | Paket siap pakai: APK, `PETUNJUK.md` (panduan pengguna), checksum, tools host |

## Pemakaian cepat

Ikuti `paket-publik-za550kl-offline-unlock/PETUNJUK.md` — periksa
checksum paket, cadangkan data, pasang APK, buat signature dari ISN
perangkat, verifikasi lokal, lalu terapkan; pada perangkat yang
sudah rooted, selesaikan melalui Termux di perangkat
(`su -c setprop sys.unlocked 1`). Keberhasilan hanya dinilai dari
`fastboot oem device-info` yang menunjukkan `Device unlocked: true`.

## Membangun dari kode sumber

```bash
sh offline-unlock/run_tests.sh            # macOS/Linux: tes Python + fuzz + JVM + build APK
sh offline-unlock/android/build-apk.sh    # hanya build APK -> android/offline-unlock.apk
```

Windows (PowerShell):

```powershell
powershell -ExecutionPolicy Bypass -File .\offline-unlock\run_tests.ps1
powershell -ExecutionPolicy Bypass -File .\offline-unlock\android\build-apk.ps1
```

Membutuhkan Android SDK dan JDK. Build dilakukan dengan
`javac + aapt2 + d8 + apksigner` tanpa Gradle dan tanpa jaringan.

## Alat host

```bash
cd offline-unlock
python3 gen_signature.py --isn M8AZCX12345678 --verify --out signature.bin
python3 test_crypto.py
```

## Lisensi

Kode dalam repository ini dilisensikan di bawah Lisensi MIT
(lihat `LICENSE`). Komponen proprietary perangkat (firmware,
`libunlock.so`, aplikasi resmi) **tidak** termasuk dan tidak
dilisensikan ulang oleh proyek ini.
