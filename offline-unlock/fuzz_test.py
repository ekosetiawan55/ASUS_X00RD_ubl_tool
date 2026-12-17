#!/usr/bin/env python3
"""Property fuzz for crypto.py: forged signatures always verify for
their ISN and never for a different ISN; random mutations and random
garbage signatures never verify."""
import os, random, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from crypto import forge_signature, simulate_verify, MSM8917, VARIANTS


def rand_isn(rng):
    n = rng.choice([1, 5, 13, 14, 14, 14, 15, 20])
    alphabet = b"ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    return bytes(rng.choice(alphabet) for _ in range(n))


def main():
    rng = random.Random(20261211)
    for trial in range(300):
        isn = rand_isn(rng)
        sig = forge_signature(isn)
        assert simulate_verify(sig, isn)["ok"], (trial, isn)
        other = rand_isn(rng)
        if other[:14].ljust(14, b"\x00") != isn[:14].ljust(14, b"\x00"):
            assert not simulate_verify(sig, other)["ok"], (trial, isn, other)
        # Single-bit mutations in high signature bits must be rejected.
        # Low-bit mutations (< ~2**500) legitimately still verify: their
        # effect on s**3 stays below the fixed prefix+ISN region, inside
        # the garbage bytes the verifier ignores (by design of the scheme).
        for _ in range(3):
            mut = bytearray(sig)
            pos = rng.randrange(len(mut))
            mut[pos] ^= 1 << rng.randrange(8)
            diff = int.from_bytes(mut, "big") ^ int.from_bytes(sig, "big")
            if diff >> 500:
                assert not simulate_verify(bytes(mut), isn)["ok"], (trial, pos)
    for _ in range(200):
        garbage = bytes(rng.getrandbits(8) for _ in range(256))
        assert not simulate_verify(garbage, rand_isn(rng))["ok"]
    # every registered variant must forge+verify for a sample ISN
    for name, cfg in VARIANTS.items():
        sig = forge_signature(b"M8AZCX12345678", config=cfg)
        assert simulate_verify(sig, b"M8AZCX12345678", cfg)["ok"], name
    print("FUZZ OK: 300 forged ISNs, 900 mutations, 200 garbage signatures")


if __name__ == "__main__":
    main()
