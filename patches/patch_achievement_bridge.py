#!/usr/bin/env python3
"""Patch NWCompat greenworks so every Steam achievement reaches Android generically."""
from pathlib import Path
import sys

path = Path(sys.argv[1] if len(sys.argv) > 1 else "nwcompat/node/greenworks.js")
if not path.is_file():
    raise SystemExit(f"NWCompat greenworks source not found: {path}")

source = path.read_text(encoding="utf-8")
marker = "// MudahDI: forward the original Steam achievement ID to Android"
if marker in source:
    raise SystemExit("Achievement bridge patch already applied")

needle = """        nwcompat.savedData.achievements[id] = true;
        nwcompat.saveData();"""
replacement = needle + """
        """ + marker + """
        try {
            if (typeof window !== "undefined" && window.omoriAchievements
                    && typeof window.omoriAchievements.unlock === "function") {
                window.omoriAchievements.unlock(id);
            }
        } catch (error) {
            console.error("Android achievement bridge failed:", error);
        }"""
if source.count(needle) != 1:
    raise SystemExit("Expected one greenworks activation save block; refusing an unsafe patch")
path.write_text(source.replace(needle, replacement), encoding="utf-8")
print(f"Patched generic Steam achievement bridge in {path}")
