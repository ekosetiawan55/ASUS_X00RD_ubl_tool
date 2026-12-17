#!/usr/bin/env python3
import os, sys, unittest
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from crypto import (MSM8917, MSM8937, VARIANTS, forge_signature,
                    simulate_verify, pkcs1_type1_check, N, RSA_SIZE)


class TestForge(unittest.TestCase):
    def test_14char_isn(self):
        isn = b"M8AZCX12345678"
        sig = forge_signature(isn)
        self.assertEqual(len(sig), RSA_SIZE)
        self.assertLess(int.from_bytes(sig, "big"), N)
        r = simulate_verify(sig, isn)
        self.assertTrue(r["ok"], r)
        self.assertEqual(r["message"][:14], isn)

    def test_short_isn_zero_padded(self):
        isn = b"SHORT123"
        sig = forge_signature(isn)
        r = simulate_verify(sig, isn)
        self.assertTrue(r["ok"], r)

    def test_long_isn_truncated_to_14(self):
        isn = b"TOOLONGISN1234567890"
        sig = forge_signature(isn)
        self.assertTrue(simulate_verify(sig, isn)["ok"])
        # first-14 equivalence: differs only after byte 14 -> still ok
        self.assertTrue(simulate_verify(sig, isn[:14] + b"ZZZZZZ")["ok"])

    def test_wrong_isn_rejected(self):
        sig = forge_signature(b"M8AZCX12345678")
        self.assertFalse(simulate_verify(sig, b"OTHERISN123456")["ok"])

    def test_tampered_signature_rejected(self):
        sig = bytearray(forge_signature(b"M8AZCX12345678"))
        sig[-1] ^= 0x01
        self.assertFalse(simulate_verify(bytes(sig), b"M8AZCX12345678")["ok"])

    def test_wrong_length_rejected(self):
        self.assertFalse(simulate_verify(b"\x01" * 255, b"X" * 14)["ok"])

    def test_pkcs1_min_padding_enforced(self):
        block = b"\x00\x01" + b"\xff" * 7 + b"\x00" + b"A" * 14 + b"G" * 230
        block = block[:RSA_SIZE].ljust(RSA_SIZE, b"G")
        self.assertIsNone(pkcs1_type1_check(block))
        block = b"\x00\x01" + b"\xff" * 8 + b"\x00" + b"A" * 14 + b"G" * 230
        block = block[:RSA_SIZE].ljust(RSA_SIZE, b"G")
        self.assertIsNotNone(pkcs1_type1_check(block))

    def test_msm8937_registered_and_identical_constants(self):
        # libunlock.so MSM8937 terbukti byte-identik dengan MSM8917
        # (laporan analisis pipeline firmware), jadi konfigurasi harus sama.
        self.assertEqual(set(VARIANTS), {"msm8917", "msm8937"})
        self.assertEqual(MSM8937.modulus_hex, MSM8917.modulus_hex)
        self.assertEqual(MSM8937.e, MSM8917.e)
        self.assertEqual(MSM8937.isn_compare_len, MSM8917.isn_compare_len)

    def test_msm8937_forge_and_cross_verify(self):
        isn = b"M8AZCX12345678"
        sig = forge_signature(isn, config=MSM8937)
        self.assertTrue(simulate_verify(sig, isn, MSM8937)["ok"])
        # biner verifier identik -> signature 8937 juga lolos di konfigurasi
        # 8917 dan sebaliknya (cross-variant compatibility).
        self.assertTrue(simulate_verify(sig, isn, MSM8917)["ok"])
        sig17 = forge_signature(isn, config=MSM8917)
        self.assertTrue(simulate_verify(sig17, isn, MSM8937)["ok"])
        self.assertFalse(simulate_verify(sig, b"OTHERISN123456", MSM8937)["ok"])

    def test_signature_cube_has_desired_prefix(self):
        isn = b"M8AZCX12345678"
        sig = forge_signature(isn)
        s = int.from_bytes(sig, "big")
        block = pow(s, 3, N).to_bytes(RSA_SIZE, "big")
        self.assertTrue(block.startswith(b"\x00\x01" + b"\xff" * 8 + b"\x00" + isn))
        # no modular reduction happened: s**3 == block integer
        self.assertEqual(s ** 3, int.from_bytes(block, "big"))


if __name__ == "__main__":
    unittest.main(verbosity=2)
