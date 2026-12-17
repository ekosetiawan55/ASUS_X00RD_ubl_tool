#!/usr/bin/env python3
"""Host CLI: generate / verify offline unlock signatures (MSM8917/MSM8937)."""
import argparse, base64, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from crypto import VARIANTS, forge_signature, simulate_verify, target14


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--isn", required=True,
                    help="device ISN (ro.isn), e.g. M8AZCX12345678")
    ap.add_argument("--out", default=None,
                    help="write raw 256-byte signature to this file")
    ap.add_argument("--base64", action="store_true",
                    help="also print Base64 form (as the server would send)")
    ap.add_argument("--verify", action="store_true",
                    help="self-verify against the simulated libunlock verifier")
    ap.add_argument("--variant", default="msm8917", choices=sorted(VARIANTS),
                    help="SoC variant of the target device (default msm8917)")
    a = ap.parse_args()

    config = VARIANTS[a.variant]
    isn = a.isn.encode()
    sig = forge_signature(isn, config=config)
    print(f"variant      : {config.name} (e={config.e}, rsa={config.rsa_size}B)")
    print(f"ISN target14 : {target14(isn, config)!r}")
    print(f"signature    : {len(sig)} bytes, sha256="
          f"{__import__('hashlib').sha256(sig).hexdigest()}")
    if a.verify:
        r = simulate_verify(sig, isn, config)
        print(f"self-verify  : ok={r['ok']} stage={r['stage']}")
        if not r["ok"]:
            return 1
    if a.base64:
        print("base64       :", base64.b64encode(sig).decode())
    if a.out:
        with open(a.out, "wb") as f:
            f.write(sig)
        print(f"written      : {a.out}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
