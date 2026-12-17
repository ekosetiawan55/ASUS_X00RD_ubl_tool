package com.example.offlineunlock;

import android.app.Activity;
import android.os.Bundle;
import android.util.Base64;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.asus.unlock.device.Device;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * Offline ZA550KL (MSM8917/MSM8937) unlock tool. The SoC variant is
 * auto-detected from ro.board.platform; see VariantConfig.forPlatform.
 *
 * Generates the 256-byte unlock signature locally (see
 * SignatureForge), optionally applying it through the original
 * libunlock.so when that library can be loaded on the device.
 * No network permission is requested or used.
 */
public class MainActivity extends Activity {

    private static final String TAG = "OFFLINEUNL";

    private EditText isnInput;
    private TextView logView;
    private TextView resultView;
    private byte[] signature;
    private boolean nativeLoaded;
    private VariantConfig variantConfig = VariantConfig.MSM8917;
    private String platform = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        detectVariant();
        buildUi();
        log("Aplikasi siap. Perangkat target: ZA550KL (" + platform + ").");
        String isn = readIsnProperty();
        if (!isn.isEmpty()) {
            isnInput.setText(isn);
            log("ro.isn terbaca: " + isn);
        } else {
            log("ro.isn tidak terbaca; silakan isi ISN manual dari label perangkat.");
        }
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("Offline Unlock — ZA550KL ("
                + (platform.isEmpty() ? "platform tidak terbaca" : platform) + ")");
        title.setTextSize(20);
        root.addView(title);

        TextView warn = new TextView(this);
        warn.setText("Peringatan: unlock bersifat permanen, garansi hangus, "
                + "dan seluruh data internal akan TERHAPUS. Cadangkan data dulu. "
                + "Aplikasi ini bekerja tanpa internet.");
        root.addView(warn);

        isnInput = new EditText(this);
        isnInput.setHint("ISN perangkat (ro.isn)");
        root.addView(isnInput);

        Button readIsn = button("Baca ISN dari perangkat", v -> {
            String isn = readIsnProperty();
            if (isn.isEmpty()) {
                isn = tryNativeId();
            }
            if (!isn.isEmpty()) {
                isnInput.setText(isn);
                log("ISN: " + isn);
            } else {
                log("Gagal membaca ISN otomatis; isi manual.");
            }
        });
        root.addView(readIsn);

        Button forge = button("Buat Signature (offline)", v -> doForge());
        root.addView(forge);

        Button verify = button("Verifikasi Lokal", v -> doVerify());
        root.addView(verify);

        Button applyNative = button("Terapkan via libunlock.so", v -> doApplyNative());
        root.addView(applyNative);

        Button setProp = button("Set prop sys.unlocked=1 (fallback)", v -> doSetProp());
        root.addView(setProp);

        resultView = new TextView(this);
        root.addView(resultView);

        logView = new TextView(this);
        logView.setTextIsSelectable(true);
        root.addView(logView);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
    }

    private Button button(String text, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(listener);
        return b;
    }

    private synchronized void log(String msg) {
        Log.d(TAG, msg);
        if (logView != null) {
            logView.append("\n" + msg);
        }
    }

    private void detectVariant() {
        platform = readProperty("ro.board.platform");
        VariantConfig detected = VariantConfig.forPlatform(platform);
        if (detected != null) {
            variantConfig = detected;
        } else {
            // Unknown platform: fall back to MSM8917 constants (libraries are
            // byte-identical across both ZA550KL variants) and warn in log.
            variantConfig = VariantConfig.MSM8917;
            log("Platform '" + platform + "' tidak dikenal; memakai konstanta "
                    + "MSM8917 sebagai fallback.");
        }
    }

    private String readProperty(String key) {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            Method get = sp.getMethod("get", String.class, String.class);
            Object v = get.invoke(null, key, "");
            return v == null ? "" : v.toString();
        } catch (Throwable t) {
            log("SystemProperties.get(" + key + ") gagal: " + t);
            return "";
        }
    }

    private String readIsnProperty() {
        return readProperty("ro.isn");
    }

    private String tryNativeId() {
        if (!ensureNativeLoaded()) {
            return "";
        }
        try {
            String v = Device.nativeID();
            return v == null ? "" : v;
        } catch (Throwable t) {
            log("getNativeID gagal: " + t);
            return "";
        }
    }

    private boolean ensureNativeLoaded() {
        if (nativeLoaded) {
            return true;
        }
        // On this firmware libunlock.so does NOT live in /system/lib{,64};
        // it is in /system/fake-libs (32-bit) and /system/fake-libs64
        // (64-bit) inside system.img.
        // Log process bitness + file existence first, so a later
        // "not found" from dlopen can be told apart from a missing file.
        boolean is64 = android.os.Build.SUPPORTED_64_BIT_ABIS.length > 0
                && (android.os.Build.SUPPORTED_64_BIT_ABIS[0]
                        .equals(android.os.Build.SUPPORTED_ABIS[0]));
        log("ABIs=" + java.util.Arrays.toString(
                android.os.Build.SUPPORTED_ABIS) + " proses64=" + is64);
        String[] paths = is64
                ? new String[]{"/system/fake-libs64/libunlock.so",
                        "/system/lib64/libunlock.so",
                        "/system/lib/libunlock.so"}
                : new String[]{"/system/fake-libs/libunlock.so",
                        "/system/lib/libunlock.so",
                        "/system/lib64/libunlock.so"};
        for (String p : paths) {
            log("cek " + p + " exists=" + new File(p).exists());
        }
        String[] attempts = {"unlock", "unlock.asus"};
        for (String name : attempts) {
            try {
                System.loadLibrary(name);
                nativeLoaded = true;
                log("Library termuat: lib" + name + ".so");
                return true;
            } catch (Throwable t) {
                log("loadLibrary(" + name + ") gagal: " + t.getMessage());
            }
        }
        for (String p : paths) {
            try {
                System.load(p);
                nativeLoaded = true;
                log("Library termuat dari " + p);
                return true;
            } catch (Throwable t) {
                log("System.load(" + p + ") gagal: " + t.getMessage());
            }
        }
        return false;
    }

    private byte[] currentIsnBytes() {
        return isnInput.getText().toString().trim().getBytes();
    }

    private void doForge() {
        byte[] isn = currentIsnBytes();
        if (isn.length == 0) {
            log("ISN kosong.");
            return;
        }
        for (byte b : isn) {
            if (b < 0x20 || b > 0x7e) {
                log("ISN mengandung karakter non-printable; periksa kembali.");
                return;
            }
        }
        int cmpLen = variantConfig.isnCompareLen;
        if (isn.length > cmpLen) {
            log("PERINGATAN: ISN lebih dari " + cmpLen + " karakter; library hanya "
                    + "membandingkan " + cmpLen + " byte pertama.");
        } else if (isn.length < cmpLen) {
            log("PERINGATAN: ISN kurang dari " + cmpLen + " karakter; bagian akhir "
                    + "akan dicocokkan sebagai byte nol.");
        }
        try {
            long t0 = System.nanoTime();
            signature = SignatureForge.forge(isn, variantConfig);
            long ms = (System.nanoTime() - t0) / 1000000;
            String sha = sha256Hex(signature);
            String b64 = Base64.encodeToString(signature, Base64.NO_WRAP);
            resultView.setText("Varian: " + variantConfig.name + " (" + platform + ")\n"
                    + "Signature: " + signature.length + " byte\nSHA-256: "
                    + sha + "\nWaktu forge: " + ms + " ms");
            log("Signature dibuat untuk ISN " + new String(isn)
                    + " [varian " + variantConfig.name + "]");
            log("Base64: " + b64.substring(0, Math.min(64, b64.length())) + "...");
            saveSignatureFile();
        } catch (Throwable t) {
            log("Forge gagal: " + t);
        }
    }

    private void saveSignatureFile() {
        try {
            File dir = getExternalFilesDir(null);
            if (dir == null) {
                dir = getFilesDir();
            }
            File out = new File(dir, "signature.bin");
            FileOutputStream fos = new FileOutputStream(out);
            fos.write(signature);
            fos.close();
            log("Signature tersimpan: " + out.getAbsolutePath());
        } catch (Throwable t) {
            log("Simpan file gagal: " + t);
        }
    }

    private void doVerify() {
        if (signature == null) {
            log("Belum ada signature; buat dulu.");
            return;
        }
        boolean ok = SignatureForge.simulateVerify(signature, currentIsnBytes(),
                variantConfig);
        log("Verifikasi lokal: " + (ok ? "LOLOS (simulasi library)" : "GAGAL"));
    }

    private void doApplyNative() {
        if (signature == null) {
            log("Belum ada signature; buat dulu.");
            return;
        }
        if (!ensureNativeLoaded()) {
            log("libunlock.so tidak dapat dimuat di perangkat ini.");
            return;
        }
        try {
            log("getNativeKey() = " + Device.nativeKey());
            log("getNativeID() = " + Device.nativeID());
            log("Memanggil writeNativeSign(" + signature.length + " byte)...");
            Device.writeSign(signature);
            log("writeNativeSign selesai. Periksa logcat tag UNLOCK(JNI) "
                    + "untuk hasil verifikasi di library.");
            log("Mencoba reboot reason " + safeReason() + " ...");
            rebootViaReflection();
        } catch (Throwable t) {
            log("writeNativeSign gagal: " + t);
        }
    }

    private String safeReason() {
        try {
            return Device.nativeReason();
        } catch (Throwable t) {
            return "reboot-oem8";
        }
    }

    private void rebootViaReflection() {
        try {
            Object pm = getSystemService("power");
            Method m = pm.getClass().getMethod("reboot", String.class);
            m.invoke(pm, safeReason());
            log("Reboot dipanggil.");
        } catch (Throwable t) {
            log("Reboot gagal (butuh izin sistem): " + t);
        }
    }

    private void doSetProp() {
        try {
            Process p = Runtime.getRuntime().exec(
                    new String[]{"/system/bin/setprop", "sys.unlocked", "1"});
            int rc = p.waitFor();
            log("setprop sys.unlocked=1 exit=" + rc);
            String now = "";
            try {
                Class<?> sp = Class.forName("android.os.SystemProperties");
                Method get = sp.getMethod("get", String.class, String.class);
                Object v = get.invoke(null, "sys.unlocked", "");
                now = v == null ? "" : v.toString();
            } catch (Throwable ignored) {
            }
            log("Nilai sys.unlocked sekarang: '" + now + "'");
        } catch (Throwable t) {
            log("setprop gagal: " + t);
        }
    }

    private static String sha256Hex(byte[] data) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : d) {
                sb.append(String.format(Locale.US, "%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return "?";
        }
    }
}
