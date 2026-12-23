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
        let androidBridgeConnected = false;
        """ + marker + """
        try {
            if (typeof window !== "undefined" && window.omoriAchievements
                    && typeof window.omoriAchievements.unlock === "function") {
                window.omoriAchievements.unlock(id);
                androidBridgeConnected = true;
            }
        } catch (error) {
            console.error("Android achievement bridge failed:", error);
        }"""
if source.count(needle) != 1:
    raise SystemExit("Expected one greenworks activation save block; refusing an unsafe patch")
source = source.replace(needle, replacement)
toast_needle = """        const el = nwcompat.createAchievementElement(info.name, info.description, info.img, id);
        document.querySelector(".nwcompat-achievement-area").appendChild(el);

        setTimeout(() => {
            document.getElementById(id)?.remove();
        }, 5000);"""
toast_replacement = """        // Android renders the same non-interactive toast natively when its bridge exists.
        // Keep NWCompat's DOM popup only for non-Android hosts.
        if (!androidBridgeConnected) {
            const el = nwcompat.createAchievementElement(info.name, info.description, info.img, id);
            document.querySelector(".nwcompat-achievement-area").appendChild(el);

            setTimeout(() => {
                document.getElementById(id)?.remove();
            }, 5000);
        }"""
if source.count(toast_needle) != 1:
    raise SystemExit("Expected one NWCompat DOM popup block; refusing an unsafe patch")
source = source.replace(toast_needle, toast_replacement)
path.write_text(source, encoding="utf-8")
print(f"Patched generic Steam achievement bridge in {path}")
