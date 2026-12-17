import com.example.offlineunlock.SignatureForge;
import com.example.offlineunlock.VariantConfig;

import java.security.MessageDigest;

/** Host JVM test: Java forge must match the Python reference output. */
public class TestSignatureForge {
    public static void main(String[] args) throws Exception {
        byte[] isn = "M8AZCX12345678".getBytes();
        byte[] sig = SignatureForge.forge(isn, VariantConfig.MSM8917);
        check(sig.length == 256, "length 256");
        check(SignatureForge.simulateVerify(sig, isn, VariantConfig.MSM8917),
                "self verify");
        check(!SignatureForge.simulateVerify(sig,
                "OTHERISN123456".getBytes(), VariantConfig.MSM8917),
                "wrong isn rejected");

        byte[] d = MessageDigest.getInstance("SHA-256").digest(sig);
        StringBuilder sb = new StringBuilder();
        for (byte b : d) {
            sb.append(String.format("%02x", b));
        }
        String expectedPython =
                "f9649fba34212fe67cb3333711fb963f3d519fb36988b118ce5f53b8cf7585aa";
        check(expectedPython.equals(sb.toString()),
                "byte-identical to Python reference: " + sb);

        // MSM8937: libunlock.so byte-identical to MSM8917, so the forged
        // signature (and its SHA-256) must be the same, and each variant's
        // config must verify the other's signature.
        byte[] sig37 = SignatureForge.forge(isn, VariantConfig.MSM8937);
        check(SignatureForge.simulateVerify(sig37, isn, VariantConfig.MSM8937),
                "msm8937 self verify");
        check(SignatureForge.simulateVerify(sig37, isn, VariantConfig.MSM8917),
                "msm8937 signature verifies under msm8917 config");
        check(SignatureForge.simulateVerify(sig, isn, VariantConfig.MSM8937),
                "msm8917 signature verifies under msm8937 config");
        check(!SignatureForge.simulateVerify(sig37,
                "OTHERISN123456".getBytes(), VariantConfig.MSM8937),
                "msm8937 wrong isn rejected");
        byte[] d37 = MessageDigest.getInstance("SHA-256").digest(sig37);
        StringBuilder sb37 = new StringBuilder();
        for (byte b : d37) {
            sb37.append(String.format("%02x", b));
        }
        check(expectedPython.equals(sb37.toString()),
                "msm8937 byte-identical to Python reference: " + sb37);
        check(VariantConfig.forPlatform("msm8917") == VariantConfig.MSM8917,
                "forPlatform msm8917");
        check(VariantConfig.forPlatform("msm8937") == VariantConfig.MSM8937,
                "forPlatform msm8937");
        check(VariantConfig.forPlatform("unknown") == null,
                "forPlatform unknown -> null");
        System.out.println("TestSignatureForge: ALL OK");
    }

    private static void check(boolean cond, String label) {
        if (!cond) {
            throw new AssertionError("FAILED: " + label);
        }
        System.out.println("  ok: " + label);
    }
}
