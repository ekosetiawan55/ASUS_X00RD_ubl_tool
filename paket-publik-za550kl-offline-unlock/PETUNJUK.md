# Panduan Offline Unlock — ASUS ZenFone Live ZA550KL

Panduan ini untuk pemilik perangkat **ASUS ZenFone Live ZA550KL**
(varian MSM8917 dan MSM8937) yang ingin menjalankan aplikasi
*Offline Unlock ZA550KL* pada perangkatnya sendiri.

> **Status pengujian:** pengujian pada unit pengembangan telah
> selesai. Dokumen ini adalah panduan pemakaian hasil pengujian
> tersebut, bukan formulir uji yang perlu dikirim kembali.
> Keberhasilan pada perangkat lain tidak dijamin — baca seluruh
> peringatan dan batasan di bawah ini sebelum melanjutkan.

> **Catatan varian yang teruji:** Pengujian perangkat fisik telah
> dilakukan pada ASUS Zenfone Live **L1 (MSM8917)** dan **L2
> (MSM8937)**. Pada unit L2, penguji melaporkan unlock berhasil
> setelah menyelesaikan Langkah 5 melalui Termux pada perangkat
> yang sudah di-root (17 Desember 2026). Keberhasilan tetap hanya
> dinilai dari `Device unlocked: true` pada Langkah 6.

## Peringatan dan risiko

- Membuka kunci bootloader bersifat **permanen**, dapat
  membatalkan garansi, dan dapat membuat perangkat tidak lagi
  menerima pembaruan resmi seperti semula.
- Proses unlock yang berhasil **menghapus seluruh data internal**.
  Cadangkan data terlebih dahulu (prosedur di bagian Backup).
- Jangan mem-flash berkas dari perangkat atau firmware lain.
  Varian MSM8917 dan MSM8937 tidak boleh tertukar.
- Aplikasi ini disediakan apa adanya tanpa jaminan apa pun.
  Risiko kerusakan perangkat sepenuhnya ditanggung pemilik.

## Istilah singkat

- **UBL (unlock bootloader):** membuka kunci bootloader agar
  sistem dapat diubah (recovery kustom, ROM lain, dsb.).
- **Fastboot:** mode bootloader yang dipakai untuk memeriksa
  status kunci dan menulis partisi dari komputer.
- **Verifier:** bagian library `libunlock.so` bawaan firmware
  yang memeriksa signature unlock terhadap ISN perangkat.
- **ISN:** nomor seri elektronik perangkat (properti `ro.isn`).
- **setprop:** perintah menyetel properti sistem; dalam alur ini
  properti yang relevan adalah `sys.unlocked`.

## Yang aplikasi ini lakukan — dan tidak lakukan

Aplikasi membuat signature unlock secara lokal di perangkat
(tanpa internet), memverifikasinya dengan simulator perilaku
library asli, lalu menerapkannya lewat `libunlock.so` bawaan
firmware perangkat. Library itulah yang memeriksa signature
terhadap ISN perangkat.

Yang **tidak** dilakukan aplikasi:

- Aplikasi **tidak melakukan root** dan tidak memasang alat root
  apa pun.
- Aplikasi **tidak dapat menyetel `sys.unlocked` pada perangkat
  stok tanpa root.** Sistem Android memang menolak penulisan
  properti itu dari aplikasi biasa maupun shell `adb`. Pada
  perangkat stok, langkah "Terapkan" akan berhenti pada
  penolakan tersebut — itu perilaku sistem yang normal, bukan
  tanda aplikasi rusak.
- Langkah sampai berhasil mensyaratkan perangkat **sudah rooted
  dengan metode pilihan pemiliknya sendiri** (di luar aplikasi
  ini), agar sisa rantai dapat diselesaikan dari konteks berizin.
  Panduan ini tidak mengajarkan satu metode root tertentu.

## Prasyarat

- Perangkat ZA550KL MSM8917 atau MSM8937 dengan firmware yang
  cocok dengan perangkatnya (catat build dari
  `adb shell getprop ro.build.fingerprint`).
- Komputer dengan `adb` dan `fastboot` terpasang, kabel USB.
- **Backup selesai dan terverifikasi** (bagian berikutnya).
- Untuk tahap penyelesaian: perangkat sudah dalam keadaan
  rooted dari metode pilihan pemilik, dan aplikasi **Termux**
  sudah terpasang pada perangkat (dari sumber resmi, misalnya
  F-Droid atau GitHub Termux — bukan APK modifikasi) untuk
  menjalankan Langkah 5.

## Backup (wajib, sebelum langkah apa pun)

1. Salin data pengguna ke komputer dan **buka contoh hasilnya**
   untuk memastikan salinan dapat dibaca:
   `adb pull /sdcard/DCIM`, `Pictures`, `Download`, `Documents`,
   `Music`, `Movies`.
2. Ekspor kontak ke berkas `.vcf` dari aplikasi Kontak, salin ke
   komputer. Buat backup chat dari dalam aplikasi chat itu
   sendiri (folder biasa tidak mencakup database chat).
3. Pindahkan kode 2FA authenticator ke perangkat lain dan uji
   satu kali. Kode ini tidak ikut dalam salinan folder biasa.
4. Pastikan kata sandi akun penting tersimpan di luar perangkat.
5. Simpan firmware stok yang persis sesuai build perangkat
   (nama berkas dan SHA-256-nya dicatat). Firmware hanya disimpan
   sebagai bahan pemulihan — jangan di-flash pada tahap ini.
6. Catat identitas perangkat untuk arsip pribadi:
   `adb shell getprop ro.board.platform`,
   `adb shell getprop ro.build.fingerprint`,
   `adb shell getprop ro.isn`. Jangan sebarkan ISN/IMEI lengkap
   di ruang publik.

## Langkah pemakaian

### 1. Periksa integritas paket

```bash
shasum -a 256 offline-unlock.apk        # macOS/Linux
Get-FileHash offline-unlock.apk -Algorithm SHA256   # Windows PowerShell
```

Bandingkan dengan baris `offline-unlock.apk` pada
`SHA256SUMS.txt`. Bila berbeda, jangan pasang — unduh/peroleh
ulang paketnya.

### 2. Pasang aplikasi

```bash
adb install offline-unlock.apk
```

Bila gagal karena konflik signature dengan pemasangan lama:

```bash
adb uninstall com.example.offlineunlock
adb install offline-unlock.apk
```

### 3. Buat dan verifikasi signature

1. Buka aplikasi **Offline Unlock ZA550KL**.
2. Tekan **Baca ISN dari perangkat**. Bila kosong, isi manual
   dengan output `adb shell getprop ro.isn` tanpa spasi.
   Peringatan aplikasi tentang panjang ISN adalah normal;
   library hanya membandingkan 14 byte pertama.
3. Tekan **Buat Signature (offline)**. SHA-256 signature akan
   **berbeda pada tiap perangkat** karena terikat ISN — tidak
   ada satu nilai benar yang berlaku umum.
4. Tekan **Verifikasi Lokal** — harus menampilkan `LOLOS`.
   Bila gagal, periksa kembali ISN yang dipakai sebelum lanjut.

### 4. Terapkan lewat library asli

Tekan **Terapkan via libunlock.so**. Aplikasi akan memuat
`libunlock.so` dari firmware perangkat dan meneruskan signature
untuk diperiksa verifier asli.

Untuk melihat hasil pemeriksaan library, bersihkan dan ambil
logcat sebelum/sesudah menekan tombol:

```bash
adb logcat -c
adb logcat -d | grep -iE "UNLOCK|OFFLINEUNL|yutao|signature|isn"
```

Windows PowerShell (hindari berkas UTF-16):

```powershell
adb logcat -d | Out-File -Encoding ascii logcat.txt
```

Tanda pemeriksaan lolos pada log library:

```text
signature decrypted is <ISN perangkat>...
get isn from server success <ISN>!!!
```

Catatan: tombol reboot di dalam aplikasi membutuhkan izin
sistem dan akan gagal pada aplikasi biasa. Itu normal —
lakukan reboot dari luar aplikasi (`adb reboot`).

### 5. Selesaikan hanya bila perangkat sudah rooted (via Termux)

Hanya pada perangkat yang **sudah rooted oleh metode pemilik
sendiri**, selesaikan sisa rantai dari dalam aplikasi **Termux**
pada perangkat itu sendiri:

1. Buka aplikasi Termux di perangkat. Bila Magisk meminta izin
   root untuk Termux, izinkan.
2. Jalankan persis perintah berikut **di dalam Termux**
   (bukan dari komputer):

```bash
su -c setprop sys.unlocked 1
getprop sys.unlocked
```

Nilai yang terbaca harus `1`. Bila tetap kosong, konteks root
perangkat Anda tidak berizin menyetel properti ini — berhenti
di situ; jangan mencoba alat eskalasi lain dari panduan ini.

> Catatan: tombol "Set prop sys.unlocked=1 (fallback)" di
> aplikasi **tidak** memakai `su`, sehingga akan selalu gagal
> (`exit=1`, nilai tetap kosong) walaupun perangkat sudah
> rooted. Itu perilaku normal — penyelesaian yang berlaku
> adalah perintah `su` melalui Termux di atas.

### 6. Verifikasi hasil (satu-satunya kriteria berhasil)

```bash
adb reboot bootloader
fastboot oem device-info
```

Keberhasilan dinilai **hanya** dari baris ini:

```text
(bootloader)    Device unlocked: true
```

Bukan dari tidak adanya pesan error pada langkah lain. Setelah
terverifikasi, kembali ke mode normal dengan `fastboot reboot`.
Perhatikan bahwa penggunaan pertama setelah unlock dapat
meminta penghapusan data — backup pada bagian awal adalah
perlindungannya.

## Hasil yang diharapkan pada perangkat stok tanpa root

Sengaja ditulis eksplisit agar tidak disalahartikan sebagai
kegagalan pemasangan:

- Pembuatan signature dan Verifikasi Lokal: berhasil.
- Pemeriksaan signature oleh library asli: berhasil (log langkah 4).
- Penyetelan `sys.unlocked` oleh aplikasi: **ditolak sistem**
  (`setProperty error`, nilai properti tetap kosong).
- `fastboot flashing unlock` pada bootloader: ditolak
  (`oem unlock is not allowed`, `get_unlock_ability: 0`).

Keempat hal di atas adalah perilaku yang teramati dan konsisten
satu sama lain. Tanpa perubahan prasyarat (konteks berizin),
hasilnya tidak akan berubah hanya dengan mencoba ulang.

## Troubleshooting singkat

| Gejala | Tindakan |
| --- | --- |
| `adb install` gagal signature | `adb uninstall com.example.offlineunlock`, pasang ulang |
| ISN tidak terbaca otomatis | Isi manual dari `adb shell getprop ro.isn`, tanpa spasi |
| Verifikasi Lokal GAGAL | ISN salah/terpotong; ulangi dari membaca ISN |
| Library gagal dimuat (`couldn't find libunlock.so`) | Laporkan baris `OFFLINEUNL` apa adanya; pada firmware ini library dapat berada di `/system/fake-libs/` atau `/system/fake-libs64/` dan aplikasi sudah mencobanya |
| `verify raw fail` / `memcmp … isn error` | Signature tidak cocok dengan ISN perangkat; buat ulang dari ISN yang benar |
| `setProperty error!!!` pada stok | Hasil yang diharapkan tanpa root/izin; lihat batasan di atas |
| Tombol setprop aplikasi `exit=1` walau sudah rooted | Normal — tombol aplikasi tidak memakai `su`; gunakan Langkah 5 via Termux (`su -c setprop sys.unlocked 1`) |
| Tombol reboot aplikasi gagal | Normal; gunakan `adb reboot` |
| `Device unlocked` tetap `false` | Belum berhasil; jangan menganggap langkah lain sebagai bukti keberhasilan |

## Bila meminta bantuan

Sertakan hanya hal berikut (jangan sertakan ISN/IMEI lengkap):

- varian platform dan build fingerprint (`getprop`),
- output `fastboot oem device-info`,
- baris log berawalan `OFFLINEUNL` dan pesan library di sekitarnya,
- apakah perangkat sudah rooted dan masih dalam keadaan stok.

## Berkas dalam paket

- `offline-unlock.apk` — aplikasi utama.
- `PETUNJUK.md` — dokumen ini.
- `SHA256SUMS.txt` — checksum integritas berkas paket.
- `tools/crypto.py`, `tools/gen_signature.py` — alat host opsional
  untuk membuat dan memeriksa signature yang sama dari komputer.

---
*Panduan publik, Desember 2026. Gunakan untuk perangkat Anda
sendiri dengan risiko Anda sendiri.*
