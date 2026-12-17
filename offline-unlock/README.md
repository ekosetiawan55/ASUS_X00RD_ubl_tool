# Kode sumber Offline Unlock ZA550KL

Aplikasi Android dan alat host untuk membuat signature unlock
bootloader ZA550KL (MSM8917 dan MSM8937) tanpa koneksi internet,
berdasarkan perilaku `libunlock.so` bawaan firmware perangkat.
Kedua varian terdeteksi otomatis dari `ro.board.platform`;
verifier kedua varian terbukti identik perilakunya, sehingga satu
APK melayani kedua chipset. Pengujian perangkat fisik telah dilakukan
pada varian MSM8917 (Zenfone Live L1) dan MSM8937 (Zenfone Live L2);
pada unit L2 penguji melaporkan unlock berhasil setelah penyelesaian
terakhir via Termux pada perangkat yang sudah di-root (perangkat wajib
sudah rooted dan Termux terpasang untuk tahap itu).

## Berkas

| Berkas | Fungsi |
| --- | --- |
| `crypto.py` | Inti kriptografi per-varian: simulator verifier + generator signature |
| `gen_signature.py` | CLI host pembuat signature dari ISN (`--variant msm8917\|msm8937`) |
| `test_crypto.py` | Unit test Python (forge + cross-verify antarvarian) |
| `fuzz_test.py` | Fuzz host: ISN acak, mutasi bit, signature sampah |
| `android/` | Aplikasi Android Java (minSdk 23): `MainActivity`, `SignatureForge`, `VariantConfig`, jembatan JNI `Device` |
| `android/build-apk.sh` / `build-apk.ps1` | Build APK manual (macOS/Linux & Windows) |
| `run_tests.sh` / `run_tests.ps1` | Unit test + fuzz + uji JVM + build APK dalam satu perintah |

## Pemakaian host

```bash
python3 gen_signature.py --isn M8AZCX12345678 --verify --out signature.bin
python3 gen_signature.py --isn M8AZCX12345678 --variant msm8937 --verify
python3 test_crypto.py
```

## Build aplikasi

```bash
sh run_tests.sh
sh android/build-apk.sh    # -> android/offline-unlock.apk
```

Windows (PowerShell):

```powershell
powershell -ExecutionPolicy Bypass -File .\run_tests.ps1
powershell -ExecutionPolicy Bypass -File .\android\build-apk.ps1
```

Membutuhkan Android SDK (`$ANDROID_HOME` atau `~/Library/Android/sdk`)
dan JDK. Tanpa Gradle dan tanpa jaringan.

## Batasan

Pada perangkat stok tanpa root, aplikasi dapat membuat dan
memverifikasi signature, tetapi penulisan `sys.unlocked` oleh
library akan ditolak sistem. Lihat panduan pengguna pada folder
paket publik di root repository.
