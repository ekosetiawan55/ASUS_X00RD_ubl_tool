package com.example.offlineunlock;

import java.math.BigInteger;

/** Per-SoC constants extracted from that variant's libunlock.so. */
public final class VariantConfig {

    public final String name;
    public final String modulusHex;
    public final int e;
    public final int rsaSize;
    public final int isnCompareLen;
    public final int minFf;

    private BigInteger cachedN;

    public VariantConfig(String name, String modulusHex, int e,
                         int rsaSize, int isnCompareLen, int minFf) {
        this.name = name;
        this.modulusHex = modulusHex;
        this.e = e;
        this.rsaSize = rsaSize;
        this.isnCompareLen = isnCompareLen;
        this.minFf = minFf;
    }

    public BigInteger n() {
        if (cachedN == null) {
            cachedN = new BigInteger(modulusHex, 16);
        }
        return cachedN;
    }

    /** Constants from MSM8917 libunlock.so (firmware 15.01.1911.130). */
    public static final VariantConfig MSM8917 = new VariantConfig(
            "msm8917",
            SignatureForge.MODULUS_HEX,
            3,
            256,
            14,
            8);

    /**
     * Constants from MSM8937 libunlock.so (firmware 15.07.1911.44).
     * That library is byte-identical to the MSM8917 one (SHA-256 32-bit
     * ac8935bb..., 64-bit af9187a6...), so every constant matches MSM8917.
     */
    public static final VariantConfig MSM8937 = new VariantConfig(
            "msm8937",
            SignatureForge.MODULUS_HEX,
            3,
            256,
            14,
            8);

    /** Pick a config by ro.board.platform value; null if unsupported. */
    public static VariantConfig forPlatform(String platform) {
        if (platform == null) {
            return null;
        }
        switch (platform.trim().toLowerCase(java.util.Locale.US)) {
            case "msm8917":
                return MSM8917;
            case "msm8937":
                return MSM8937;
            default:
                return null;
        }
    }
}
