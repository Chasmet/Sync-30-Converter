#!/usr/bin/env python3
"""Restore Sync 30 Converter's upload keystore to a new private directory."""
import argparse
import base64
import getpass
import hashlib
import json
import os
from pathlib import Path
import shutil

from cryptography.exceptions import InvalidTag
from cryptography.hazmat.primitives.ciphers.aead import AESGCM

APP = "com.sync30.converter"
HEADER = b"Sync 30 Numerique|com.sync30.converter|upload-v1"
PREFIX = "S30C1-"


def restore(archive_path, destination, code):
    archive = json.loads(Path(archive_path).read_text(encoding="utf-8"))
    if archive["format"] != "sync30-converter-upload-v1" or not code.startswith(PREFIX):
        raise ValueError("Format de sauvegarde ou code incorrect.")
    key = base64.b64decode(code[len(PREFIX):], altchars=b"-_", validate=True)
    nonce = base64.b64decode(archive["nonce"], validate=True)
    ciphertext = base64.b64decode(archive["ciphertext"], validate=True)
    data = json.loads(AESGCM(key).decrypt(nonce, ciphertext, HEADER))
    if data["package"] != APP or data["alias"] != "converter-upload":
        raise ValueError("Identité du coffre incorrecte.")
    raw = base64.b64decode(data["keystore"], validate=True)
    if hashlib.sha256(raw).hexdigest() != data["keystoreSha256"]:
        raise ValueError("Intégrité du keystore incorrecte.")
    destination = Path(destination)
    destination.mkdir(mode=0o700, exist_ok=False)
    try:
        files = {
            "converter-upload.jks": raw,
            "store.pass": (data["storePassword"] + "\n").encode("ascii"),
            "key.pass": (data["keyPassword"] + "\n").encode("ascii"),
        }
        for name, value in files.items():
            descriptor = os.open(destination / name, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
            with os.fdopen(descriptor, "wb") as handle:
                handle.write(value)
    except BaseException:
        shutil.rmtree(destination)
        raise
    return data["certSha256"]


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path)
    parser.add_argument("destination", type=Path, help="nouveau dossier privé")
    args = parser.parse_args()
    try:
        fingerprint = restore(args.archive, args.destination, getpass.getpass("Code de récupération : ").strip())
    except InvalidTag:
        raise SystemExit("Échec de l’authentification. Vérifiez le code et l’archive.")
    print("Certificat d’importation SHA-256 : " + fingerprint)
