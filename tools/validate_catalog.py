#!/usr/bin/env python3
"""Validate Droidrate's device catalog and SoC tier tables.

Usage: python3 tools/validate_catalog.py
Exits non-zero on any schema or consistency error.
"""
from __future__ import annotations

import datetime as dt
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DEVICES = ROOT / "data" / "devices.json"
SOCS = ROOT / "data" / "soc_tiers.json"

REQUIRED_DEVICE_FIELDS = {
    "id", "brand", "model", "releaseDate", "discontinued",
    "osUpdatesUntil", "securityUpdatesUntil", "soc", "ramGb", "storageGb",
}
REQUIRED_NESTED = {
    "display": {"sizeInches", "resolution", "panel", "refreshHz", "peakNits", "hdr", "protection"},
    "camera": {"mainMp", "ultrawideMp", "telephotoMp", "telephotoZoom", "frontMp", "video", "ois"},
    "battery": {"capacityMah", "wiredW", "wirelessW", "reverseWirelessW"},
    "connectivity": {"network", "wifi", "bluetooth", "nfc", "usb", "satellite"},
    "build": {"ipRating", "frame", "back", "weightG", "thicknessMm", "biometrics"},
}


def parse_date(value: str | None) -> dt.date | None:
    if not value:
        return None
    return dt.date.fromisoformat(value)


def main() -> int:
    errors: list[str] = []
    devices_doc = json.loads(DEVICES.read_text())
    socs_doc = json.loads(SOCS.read_text())

    if devices_doc.get("schemaVersion") != 1:
        errors.append("devices.json schemaVersion must be 1")
    if socs_doc.get("schemaVersion") != 1:
        errors.append("soc_tiers.json schemaVersion must be 1")

    tiers = socs_doc.get("tiers", {})
    for name, tier in tiers.items():
        for key in ("cpu", "gpu", "efficiency"):
            val = tier.get(key)
            if not isinstance(val, (int, float)) or not 0 <= val <= 10:
                errors.append(f"SoC '{name}' has invalid {key}: {val}")

    seen_ids: set[str] = set()
    devices = devices_doc.get("devices", [])
    if not devices:
        errors.append("Catalog has no devices")

    for device in devices:
        did = device.get("id", "<missing id>")
        if did in seen_ids:
            errors.append(f"Duplicate device id: {did}")
        seen_ids.add(did)
        missing = REQUIRED_DEVICE_FIELDS - device.keys()
        if missing:
            errors.append(f"{did}: missing fields {sorted(missing)}")
        for group, fields in REQUIRED_NESTED.items():
            nested = device.get(group, {})
            absent = fields - nested.keys()
            if absent:
                errors.append(f"{did}: missing {group} fields {sorted(absent)}")
        for key in ("capacityMah", "wiredW", "wirelessW", "reverseWirelessW"):
            val = device.get("battery", {}).get(key)
            if val is not None and not isinstance(val, (int, float)):
                errors.append(f"{did}: battery.{key} must be numeric, got {val!r}")

        if device.get("soc") not in tiers:
            errors.append(f"{did}: SoC '{device.get('soc')}' has no tier entry")
        for key in ("releaseDate", "osUpdatesUntil", "securityUpdatesUntil"):
            if device.get(key) and parse_date(device[key]) is None:
                errors.append(f"{did}: invalid date for {key}: {device[key]}")

        release = parse_date(device.get("releaseDate"))
        sec = parse_date(device.get("securityUpdatesUntil"))
        if release and sec and sec < release:
            errors.append(f"{did}: securityUpdatesUntil precedes releaseDate")

    if errors:
        print("Catalog validation FAILED:")
        for error in errors:
            print(f"  - {error}")
        return 1

    supported = sum(
        1 for d in devices
        if (parse_date(d["osUpdatesUntil"]) or dt.date.min) >= dt.date.today()
        and (parse_date(d["securityUpdatesUntil"]) or dt.date.min) >= dt.date.today()
    )
    discontinued = sum(1 for d in devices if d["discontinued"])
    print(f"OK: {len(devices)} devices, {len(tiers)} SoC tiers, "
          f"{discontinued} discontinued, {supported} with active OS+security support")
    return 0


if __name__ == "__main__":
    sys.exit(main())
