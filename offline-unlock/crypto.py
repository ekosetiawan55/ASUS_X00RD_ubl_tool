#!/usr/bin/env python3
"""Crypto core for offline ZA550KL (MSM8917/MSM8937) unlock signature.

Replicates, from static analysis of libunlock.so (firmware 15.01.1911.130
MSM8917 and 15.07.1911.44 MSM8937; the libraries are byte-identical):

* modulus n (2048-bit) and public exponent e=3 embedded in the library;
* verify_raw(): raw RSA public operation sig**e mod n, output padded to
  256 bytes, then OpenSSL RSA_padding_check_PKCS1_type_1 semantics
  (block must be 00 01 FF..FF 00 || message, at least 8 FF bytes);
* writeNativeSign(): compares the first 14 bytes of the recovered
  message with the device ISN (ro.isn) using strncmp(..., 14).

Because e is tiny (3) and writeNativeSign only compares a 14-byte
prefix of the recovered message, a valid signature block can be
constructed offline: choose the signature integer s as the ceiling
cube root of the integer whose 256-byte representation starts with
00 01 FF*8 00 || ISN[0:14].  Since s**3 < n, the modular reduction in
verify_raw is the identity, and the recovered block is exactly s**3.

This module is pure stdlib and is shared (by port) with the Java
implementation in the Android app.
"""

MODULUS_HEX = (
    "B026096B5DFE738A4A08E1F2B2DF0888DC9B2C4A985A902CDBD1751DE883F7B65281"
    "003968E4E53718EDA9575A556757DCD5E9465C58709DF076D4F8A3AB8182A74794A4"
    "2219E3DB3AEE70998CBA40CA3ED2C96BBA99776929F2A33FE05062436EAE9016C3C7"
    "0F1915DADF641C6C6468ED2918BBA7AAFFE17E7BE205BFEE3B79D48C4B6852CDD15F"
    "B4618C277ED26AF4DCD60BB13C338BAA9E72B70F6D165B3E316754D2B759A0342546"
    "2146BEEB004B4390B854900FDABC2C79321DB1A32B0923759E559BC913E9A36B2FB6"
    "CF8ECFD115D9D13323E67CC96F120AA63DFA4ADDD531260E583C489458D3F0B51DC2"
    "AE3EA8B1C56FEEC8F52AF561F1221AC92FCD"
)
from dataclasses import dataclass


@dataclass(frozen=True)
class VariantConfig:
    """Per-SoC constants extracted from that variant's libunlock.so."""
    name: str                 # ro.board.platform value
    modulus_hex: str          # RSA public modulus n (hex)
    e: int                    # public exponent
    rsa_size: int             # modulus size in bytes
    isn_compare_len: int      # strncmp length in writeNativeSign
    min_ff: int               # enforced by RSA_padding_check_PKCS1_type_1

    @property
    def n(self) -> int:
        return int(self.modulus_hex, 16)


MSM8917 = VariantConfig(
    name="msm8917",
    modulus_hex=MODULUS_HEX,
    e=3,
    rsa_size=256,
    isn_compare_len=14,
    min_ff=8,
)

# MSM8937 (firmware 15.07.1911.44): libunlock.so 32/64-bit teridentifikasi
# byte-identik dengan MSM8917 (SHA-256 32-bit ac8935bb..., 64-bit af9187a6...;
# lihat laporan analisis pipeline firmware).
# Karena binernya sama persis, seluruh konstanta verifier ikut sama.
MSM8937 = VariantConfig(
    name="msm8937",
    modulus_hex=MODULUS_HEX,
    e=3,
    rsa_size=256,
    isn_compare_len=14,
    min_ff=8,
)

VARIANTS = {MSM8917.name: MSM8917, MSM8937.name: MSM8937}

# Backwards-compatible module constants for the default (MSM8917) variant.
N = MSM8917.n
E = MSM8917.e
RSA_SIZE = MSM8917.rsa_size
ISN_COMPARE_LEN = MSM8917.isn_compare_len
MIN_FF = MSM8917.min_ff


def _icbrt_floor(n: int) -> int:
    """Integer floor cube root (Newton iteration + fixup)."""
    if n <= 0:
        return 0
    x = 1 << ((n.bit_length() + 2) // 3 + 1)
    while True:
        y = (2 * x + n // (x * x)) // 3
        if y >= x:
            break
        x = y
    while (x + 1) ** 3 <= n:
        x += 1
    while x ** 3 > n:
        x -= 1
    return x


def _icbrt_ceil(n: int) -> int:
    r = _icbrt_floor(n)
    return r if r ** 3 == n else r + 1


def target14(isn: bytes, config: VariantConfig = MSM8917) -> bytes:
    """First isn_compare_len bytes compared against plaintext: the ISN
    (ro.isn), truncated or zero-padded on the right if shorter."""
    n = config.isn_compare_len
    return bytes(isn[:n]).ljust(n, b"\x00")


def pkcs1_type1_check(block: bytes):
    """Replicates RSA_padding_check_PKCS1_type_1 from the bundled
    OpenSSL 1.0.1j (as disassembled from libunlock.so).

    Returns the message bytes after the 00 separator, or None on error.
    """
    if len(block) < 3:
        return None
    if block[0] != 0x00 or block[1] != 0x01:
        return None
    i = 2
    while i < len(block) and block[i] == 0xFF:
        i += 1
    ff_count = i - 2
    if i >= len(block) or block[i] != 0x00:
        return None
    if ff_count <= 7:  # asm: cmp ff_count, #7 ; b.gt required
        return None
    if ff_count == len(block) - 2:  # separator is last byte -> empty msg
        return None
    return block[i + 1:]


def simulate_verify(sig: bytes, isn: bytes,
                      config: VariantConfig = MSM8917) -> dict:
    """Simulate libunlock verify_raw + writeNativeSign ISN check.

    Returns dict with keys: ok, stage, message (recovered plaintext).
    """
    if len(sig) != config.rsa_size:
        return {"ok": False, "stage": "in_len != rsa_size", "message": None}
    s = int.from_bytes(sig, "big")
    if s >= config.n:
        return {"ok": False, "stage": "signature >= modulus", "message": None}
    block_int = pow(s, config.e, config.n)
    block = block_int.to_bytes(config.rsa_size, "big")
    msg = pkcs1_type1_check(block)
    if msg is None:
        return {"ok": False, "stage": "pkcs1 padding check failed",
                "message": None}
    if msg[:config.isn_compare_len] != target14(isn, config):
        return {"ok": False, "stage": "isn mismatch", "message": msg}
    return {"ok": True, "stage": "ok", "message": msg}


def forge_signature(isn: bytes, ff_count: int = None,
                      config: VariantConfig = MSM8917) -> bytes:
    """Construct a signature accepted by simulate_verify for `config`.

    Only valid for e = 3 variants: s = ceil(cbrt(prefix || 0...0));
    since s**3 < n, the RSA public operation in the verifier yields
    exactly s**3, whose top bytes are the desired PKCS#1 block prefix.
    The remaining garbage bytes are unconstrained and never inspected
    by the ISN comparison.
    """
    if config.e != 3:
        raise ValueError("offline cube-root construction requires e = 3")
    if ff_count is None:
        ff_count = config.min_ff
    if ff_count < config.min_ff:
        raise ValueError("OpenSSL requires at least 8 FF padding bytes")
    prefix = b"\x00\x01" + b"\xff" * ff_count + b"\x00" + target14(isn, config)
    garbage_len = config.rsa_size - len(prefix)
    lower = int.from_bytes(prefix + b"\x00" * garbage_len, "big")
    upper = lower + (1 << (8 * garbage_len))  # first integer with next prefix
    s = _icbrt_ceil(lower)
    # Cube gaps near s are ~2**1368, far below the interval width
    # (2**(8*garbage_len)), so s**3 lands inside [lower, upper) directly;
    # loop defensively anyway.
    for _ in range(1000):
        cube = s ** 3
        if lower <= cube < upper:
            break
        s += 1
    else:
        raise ArithmeticError("no cube found in target interval")
    if s ** 3 >= config.n:
        raise ArithmeticError("signature would be reduced modulo n")
    sig = s.to_bytes(config.rsa_size, "big")
    res = simulate_verify(sig, isn, config)
    if not res["ok"]:
        raise ArithmeticError(f"self-verification failed: {res['stage']}")
    return sig
