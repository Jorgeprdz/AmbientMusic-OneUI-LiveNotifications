#!/usr/bin/env python3
"""Patch Pixel Ambient Music's classes2.dex for Android 17 compatibility.

Android 17 enforces `android.permission.OBSERVE_SENSOR_PRIVACY` when Android System
Intelligence's `pvx.<init>` accesses `SensorPrivacyManager`. That permission is an
internal/privileged permission and cannot be granted to a normal app, even when
declared in its manifest. ASI already degrades gracefully when the permission is
missing, but on Android 17 `Context.checkSelfPermission` still allows the call
through to the framework, which then throws a SecurityException and crashes
`AmbientMusicDetector$Service.onCreate`.

Patch the method `Lpvx;.b:(Landroid/content/Context;)Landroid/hardware/SensorPrivacyManager;`
to immediately return null (the same value the method already returns when the
permission is denied). This disables only the microphone-privacy listener, which
was already inert without the permission, and keeps PAM's service alive.

The patch is deliberately exact for the pinned PAM 1.3.5 artifact. It also
recomputes the DEX header SHA-1 signature and Adler-32 checksum.
"""

from __future__ import annotations

import argparse
import hashlib
import struct
import zlib
from pathlib import Path

DEX_ENTRY = "classes2.dex"

# Original first two instructions of pvx.b(Context):
#   const-string v0, "android.permission.OBSERVE_SENSOR_PRIVACY"
#   invoke-virtual {v4, v0}, Landroid/content/Context;.checkSelfPermission:(Ljava/lang/String;)I
ORIGINAL_PREFIX = bytes.fromhex("1a00783d6e2058010400")
EXPECTED_PATCH_OFFSET = 0x24C5FC

# const/4 v4, 0  (0x0412 little-endian: 12 04)
# return-object v4 (0x0411 little-endian: 11 04)
PATCH_BYTES = bytes.fromhex("12041104")


class DexPatchError(RuntimeError):
    pass


def refresh_dex_header(dex: bytearray) -> None:
    if len(dex) < 0x70 or not dex.startswith(b"dex\n"):
        raise DexPatchError("not a DEX file")
    if len(dex) < struct.unpack_from("<I", dex, 0x20)[0]:
        raise DexPatchError("truncated DEX file")

    signature = hashlib.sha1(dex[0x20:]).digest()
    dex[0x0C:0x20] = signature
    checksum = zlib.adler32(dex[0x0C:]) & 0xFFFFFFFF
    struct.pack_into("<I", dex, 0x08, checksum)


def verify_dex_header(dex: bytes) -> None:
    if not dex.startswith(b"dex\n"):
        raise DexPatchError("not a DEX file")
    signature = hashlib.sha1(dex[0x20:]).digest()
    if dex[0x0C:0x20] != signature:
        raise DexPatchError("DEX SHA-1 signature is stale")
    checksum = zlib.adler32(dex[0x0C:]) & 0xFFFFFFFF
    if struct.unpack_from("<I", dex, 0x08)[0] != checksum:
        raise DexPatchError("DEX Adler-32 checksum is stale")


def patch_dex(data: bytes) -> bytes:
    if data.count(ORIGINAL_PREFIX) != 1:
        raise DexPatchError(
            f"expected exactly one pvx.b prefix, found {data.count(ORIGINAL_PREFIX)}"
        )
    if data.find(ORIGINAL_PREFIX) != EXPECTED_PATCH_OFFSET:
        raise DexPatchError(
            f"unexpected pvx.b offset 0x{data.find(ORIGINAL_PREFIX):x}, "
            f"expected 0x{EXPECTED_PATCH_OFFSET:x}"
        )

    out = bytearray(data)
    out[EXPECTED_PATCH_OFFSET : EXPECTED_PATCH_OFFSET + len(PATCH_BYTES)] = PATCH_BYTES
    refresh_dex_header(out)
    verify_patched(out)
    return bytes(out)


def verify_patched(data: bytes | bytearray) -> None:
    if len(data) < EXPECTED_PATCH_OFFSET + len(PATCH_BYTES):
        raise DexPatchError("DEX file is truncated")
    if ORIGINAL_PREFIX in data:
        raise DexPatchError("original pvx.b prefix is still present")
    if bytes(data[EXPECTED_PATCH_OFFSET : EXPECTED_PATCH_OFFSET + len(PATCH_BYTES)]) != PATCH_BYTES:
        raise DexPatchError("pvx.b null-return patch is missing")
    verify_dex_header(bytes(data))


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("dex", type=Path)
    parser.add_argument(
        "--verify",
        action="store_true",
        help="verify the null-return patch and DEX header without modifying the file",
    )
    args = parser.parse_args()

    data = args.dex.read_bytes()
    if args.verify:
        verify_patched(data)
        print(f"Verified {DEX_ENTRY}: pvx.b returns null, DEX header valid")
        return 0

    patched = patch_dex(data)
    args.dex.write_bytes(patched)
    print(f"Patched {DEX_ENTRY}: pvx.b returns null, DEX header refreshed")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
