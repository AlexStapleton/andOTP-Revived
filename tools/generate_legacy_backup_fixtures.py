#!/usr/bin/env python3
"""
Generate backup files in the exact formats written by andOTP 0.9.0.1 (the last upstream release),
used by app/src/test/.../BackupCompatibilityTest.java.

This is deliberately an independent (non-Java) implementation of the file format, so the tests do
not just check the app's encryption code against itself. Format, from upstream BackupHelper /
EncryptedRestoreTask:

  Encrypted backup (.json.aes), andOTP >= 0.6.3:
    [iterations: 4-byte big-endian int][salt: 12 bytes][IV: 12 bytes][AES-GCM ciphertext || 16-byte tag]
    key = PBKDF2-HMAC-SHA1(password, salt, iterations, 32 bytes)   (iterations: random 140000-160000)

  Encrypted backup, old format (andOTP < 0.6.3):
    [IV: 12 bytes][AES-GCM ciphertext || 16-byte tag], key = SHA-256(password)

  Plain-text backup (.json): the JSON array itself (UTF-8).

Usage:  python3 tools/generate_legacy_backup_fixtures.py
Requires the "cryptography" package. Output goes to app/src/test/resources/legacy_backups/.
"""

import hashlib
import json
import os
import struct

from cryptography.hazmat.primitives.ciphers.aead import AESGCM

PASSWORD = "andOTP-0.9.0.1 test password ü"
ITERATIONS = 150000  # inside the range andOTP uses for backups

OUT_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)),
                       "..", "app", "src", "test", "resources", "legacy_backups")

# Entries as serialized by andOTP 0.9.0.1 (Entry.toJSON()). Secrets are the RFC 4226 / RFC 6238
# test keys so the generated codes can be checked against the published test vectors.
ENTRIES = [
    {   # RFC 6238 SHA1 key "12345678901234567890"
        "secret": "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ",
        "issuer": "Example SHA1",
        "label": "alice@example.com",
        "digits": 8,
        "type": "TOTP",
        "algorithm": "SHA1",
        "thumbnail": "Default",
        "last_used": 1607790000000,
        "used_frequency": 3,
        "period": 30,
        "tags": ["Work"],
    },
    {   # RFC 6238 SHA256 key "12345678901234567890123456789012"
        "secret": "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZA",
        "issuer": "Example SHA256",
        "label": "bob",
        "digits": 8,
        "type": "TOTP",
        "algorithm": "SHA256",
        "thumbnail": "GitHub",
        "last_used": 0,
        "used_frequency": 0,
        "period": 30,
        "tags": [],
    },
    {   # RFC 6238 SHA512 key "1234567890" * 6 + "1234"
        "secret": "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNA",
        "issuer": "Example SHA512",
        "label": "carol",
        "digits": 8,
        "type": "TOTP",
        "algorithm": "SHA512",
        "thumbnail": "Default",
        "last_used": 0,
        "used_frequency": 0,
        "period": 60,
        "tags": [],
    },
    {   # RFC 4226 key "12345678901234567890", counter 5 -> 254676
        "secret": "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ",
        "issuer": "Example HOTP",
        "label": "dave",
        "digits": 6,
        "type": "HOTP",
        "algorithm": "SHA1",
        "thumbnail": "Default",
        "last_used": 0,
        "used_frequency": 0,
        "counter": 5,
        "tags": ["Home", "Ünïcödé 🔐"],
    },
    {
        "secret": "JBSWY3DPEHPK3PXP",
        "issuer": "Steam",
        "label": "gamer",
        "digits": 5,
        "type": "STEAM",
        "algorithm": "SHA1",
        "thumbnail": "Steam",
        "last_used": 0,
        "used_frequency": 0,
        "tags": [],
    },
    {   # An entry as written by very old andOTP versions: no issuer/type/digits/..., lowercase secret
        "secret": "jbswy3dpehpk3pxp",
        "label": "Legacy entry",
    },
]


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    plain = json.dumps(ENTRIES, ensure_ascii=False, separators=(",", ":")).encode("utf-8")

    with open(os.path.join(OUT_DIR, "otp_accounts.json"), "wb") as f:
        f.write(plain)

    # Current encrypted format
    salt = os.urandom(12)
    iv = os.urandom(12)
    key = hashlib.pbkdf2_hmac("sha1", PASSWORD.encode("utf-8"), salt, ITERATIONS, dklen=32)
    ct = AESGCM(key).encrypt(iv, plain, None)
    with open(os.path.join(OUT_DIR, "otp_accounts.json.aes"), "wb") as f:
        f.write(struct.pack(">i", ITERATIONS) + salt + iv + ct)

    # Old encrypted format
    iv = os.urandom(12)
    key = hashlib.sha256(PASSWORD.encode("utf-8")).digest()
    ct = AESGCM(key).encrypt(iv, plain, None)
    with open(os.path.join(OUT_DIR, "otp_accounts_old_format.json.aes"), "wb") as f:
        f.write(iv + ct)

    print("Wrote fixtures to", os.path.normpath(OUT_DIR))


if __name__ == "__main__":
    main()
