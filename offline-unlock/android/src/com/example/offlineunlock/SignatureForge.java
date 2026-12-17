package com.example.offlineunlock;

import java.math.BigInteger;
import java.util.Arrays;

/**
 * Java port of the Python crypto core (see ../crypto.py).
 *
 * Replicates libunlock.so verify_raw semantics for ZA550KL (MSM8917/MSM8937,
 * whose libunlock.so binaries are byte-identical):
 * raw RSA public operation (e = 3, embedded 2048-bit modulus),
 * PKCS#1 v1.5 type-1 padding check (OpenSSL 1.0.1j logic, min 8 FF
 * bytes), then a 14-byte strncmp of the recovered message against
 * the device ISN (ro.isn).
 */
public final class SignatureForge {

    public static final String MODULUS_HEX =
            "B026096B5DFE738A4A08E1F2B2DF0888DC9B2C4A985A902CDBD1751DE883F7B65281"
          + "003968E4E53718EDA9575A556757DCD5E9465C58709DF076D4F8A3AB8182A74794A4"
          + "2219E3DB3AEE70998CBA40CA3ED2C96BBA99776929F2A33FE05062436EAE9016C3C7"
          + "0F1915DADF641C6C6468ED2918BBA7AAFFE17E7BE205BFEE3B79D48C4B6852CDD15F"
          + "B4618C277ED26AF4DCD60BB13C338BAA9E72B70F6D165B3E316754D2B759A0342546"
          + "2146BEEB004B4390B854900FDABC2C79321DB1A32B0923759E559BC913E9A36B2FB6"
          + "CF8ECFD115D9D13323E67CC96F120AA63DFA4ADDD531260E583C489458D3F0B51DC2"
          + "AE3EA8B1C56FEEC8F52AF561F1221AC92FCD";

    public static final BigInteger N = new BigInteger(MODULUS_HEX, 16);
    public static final int E = 3;
    public static final int RSA_SIZE = 256;
    public static final int ISN_COMPARE_LEN = 14;
    public static final int MIN_FF = 8;

    private static final BigInteger TWO = BigInteger.valueOf(2);
    private static final BigInteger THREE = BigInteger.valueOf(3);

    private SignatureForge() {
    }

    public static byte[] target14(byte[] isn) {
        return target14(isn, VariantConfig.MSM8917);
    }

    public static byte[] target14(byte[] isn, VariantConfig config) {
        byte[] out = new byte[config.isnCompareLen];
        System.arraycopy(isn, 0, out, 0,
                Math.min(isn.length, config.isnCompareLen));
        return out;
    }

    /** Floor integer cube root via Newton iteration + fixup. */
    public static BigInteger icbrtFloor(BigInteger n) {
        if (n.signum() <= 0) {
            return BigInteger.ZERO;
        }
        BigInteger x = BigInteger.ONE.shiftLeft((n.bitLength() + 2) / 3 + 1);
        while (true) {
            BigInteger y = TWO.multiply(x)
                    .add(n.divide(x.multiply(x)))
                    .divide(THREE);
            if (y.compareTo(x) >= 0) {
                break;
            }
            x = y;
        }
        while (x.add(BigInteger.ONE).pow(3).compareTo(n) <= 0) {
            x = x.add(BigInteger.ONE);
        }
        while (x.pow(3).compareTo(n) > 0) {
            x = x.subtract(BigInteger.ONE);
        }
        return x;
    }

    public static BigInteger icbrtCeil(BigInteger n) {
        BigInteger r = icbrtFloor(n);
        return r.pow(3).equals(n) ? r : r.add(BigInteger.ONE);
    }

    /** Replicates RSA_padding_check_PKCS1_type_1; null on error. */
    public static byte[] pkcs1Type1Check(byte[] block) {
        if (block.length < 3) {
            return null;
        }
        if (block[0] != 0x00 || block[1] != 0x01) {
            return null;
        }
        int i = 2;
        while (i < block.length && block[i] == (byte) 0xFF) {
            i++;
        }
        int ffCount = i - 2;
        if (i >= block.length || block[i] != 0x00) {
            return null;
        }
        if (ffCount <= 7) {
            return null;
        }
        if (ffCount == block.length - 2) {
            return null;
        }
        return Arrays.copyOfRange(block, i + 1, block.length);
    }

    public static byte[] toFixed256(BigInteger v) {
        return toFixed(v, RSA_SIZE);
    }

    public static byte[] toFixed(BigInteger v, int size) {
        byte[] raw = v.toByteArray();
        byte[] out = new byte[size];
        int srcPos = Math.max(0, raw.length - size);
        int len = Math.min(raw.length, size);
        System.arraycopy(raw, srcPos, out, size - len, len);
        return out;
    }

    /** Simulate libverify: returns recovered message or null. */
    public static byte[] simulateMessage(byte[] sig) {
        return simulateMessage(sig, VariantConfig.MSM8917);
    }

    public static byte[] simulateMessage(byte[] sig, VariantConfig config) {
        if (sig.length != config.rsaSize) {
            return null;
        }
        BigInteger s = new BigInteger(1, sig);
        if (s.compareTo(config.n()) >= 0) {
            return null;
        }
        BigInteger m = s.modPow(BigInteger.valueOf(config.e), config.n());
        return pkcs1Type1Check(toFixed(m, config.rsaSize));
    }

    public static boolean simulateVerify(byte[] sig, byte[] isn) {
        return simulateVerify(sig, isn, VariantConfig.MSM8917);
    }

    public static boolean simulateVerify(byte[] sig, byte[] isn,
                                         VariantConfig config) {
        byte[] msg = simulateMessage(sig, config);
        if (msg == null) {
            return false;
        }
        byte[] head = Arrays.copyOf(msg, config.isnCompareLen);
        return Arrays.equals(head, target14(isn, config));
    }

    /**
     * Construct a 256-byte signature integer s such that s^3 (no modular
     * reduction, since s < N^(1/3)) has the desired PKCS#1 block prefix.
     */
    public static byte[] forge(byte[] isn) {
        return forge(isn, VariantConfig.MSM8917);
    }

    public static byte[] forge(byte[] isn, VariantConfig config) {
        if (config.e != 3) {
            throw new IllegalArgumentException(
                    "offline cube-root construction requires e = 3");
        }
        int ff = config.minFf;
        byte[] prefix = new byte[2 + ff + 1 + config.isnCompareLen];
        prefix[0] = 0x00;
        prefix[1] = 0x01;
        Arrays.fill(prefix, 2, 2 + ff, (byte) 0xFF);
        prefix[2 + ff] = 0x00;
        System.arraycopy(target14(isn, config), 0, prefix, 3 + ff,
                config.isnCompareLen);

        byte[] lowerBytes = new byte[config.rsaSize];
        System.arraycopy(prefix, 0, lowerBytes, 0, prefix.length);
        BigInteger lower = new BigInteger(1, lowerBytes);
        BigInteger upper = lower.add(BigInteger.ONE.shiftLeft(
                8 * (config.rsaSize - prefix.length)));

        BigInteger s = icbrtCeil(lower);
        for (int i = 0; i < 1000; i++) {
            BigInteger cube = s.pow(3);
            if (cube.compareTo(lower) >= 0 && cube.compareTo(upper) < 0) {
                break;
            }
            s = s.add(BigInteger.ONE);
            if (i == 999) {
                throw new ArithmeticException("no cube in target interval");
            }
        }
        if (s.pow(3).compareTo(config.n()) >= 0) {
            throw new ArithmeticException("signature would reduce modulo n");
        }
        byte[] sig = toFixed(s, config.rsaSize);
        if (!simulateVerify(sig, isn, config)) {
            throw new ArithmeticException("self-verification failed");
        }
        return sig;
    }
}
