#!/usr/bin/env python3
from pathlib import Path
import sys

root = Path(sys.argv[1] if len(sys.argv) > 1 else "nwcompat")
gamepad = root / "patches/common/gamepad.js"
source = gamepad.read_text(encoding="utf-8")

old = "            document.body.appendChild(overlay);"
new = """            // Keep the modal inside the high-z-index gamepad layer. The root
            // ignores pointer events, but explicitly interactive children receive them.
            [\"pointerdown\", \"pointerup\", \"pointermove\", \"pointercancel\",
             \"touchstart\", \"touchmove\", \"touchend\", \"touchcancel\",
             \"mousedown\", \"mouseup\", \"click\"].forEach((type) => {
                overlay.addEventListener(type, (event) => event.stopPropagation(), { passive: true });
            });
            gamepadRoot.appendChild(overlay);"""
if source.count(old) != 1:
    raise SystemExit(f"Visual overlay patch expected one append target, found {source.count(old)}")
gamepad.write_text(source.replace(old, new, 1), encoding="utf-8")

css = root / "nwcompat.css"
styles = """
/* OMORI Android Visual Enhancement: touch-safe modal layer */
.nwcompat-gamepad .nwcompat-visual-overlay {
    position: absolute;
    inset: 0;
    z-index: 100001;
    display: flex;
    align-items: center;
    justify-content: center;
    box-sizing: border-box;
    padding: 16px;
    background: rgba(8, 9, 13, 0.78);
    pointer-events: auto;
    touch-action: pan-y;
    -webkit-tap-highlight-color: transparent;
}
.nwcompat-gamepad .nwcompat-visual-editor {
    position: relative;
    z-index: 1;
    box-sizing: border-box;
    width: min(390px, calc(100vw - 32px));
    max-height: calc(100% - 24px);
    overflow-x: hidden;
    overflow-y: auto;
    display: flex;
    flex-direction: column;
    gap: 13px;
    padding: 20px;
    border: 1px solid #59616D;
    border-radius: 18px;
    background: rgba(32, 35, 43, 0.98);
    color: #F4F0E8;
    box-shadow: 0 16px 48px rgba(0, 0, 0, 0.48);
    font-family: sans-serif;
    pointer-events: auto;
    touch-action: pan-y;
    -webkit-overflow-scrolling: touch;
}
.nwcompat-gamepad .nwcompat-visual-editor .visual-editor-title {
    color: #F4F0E8;
    font-size: 14px;
    font-weight: 800;
    letter-spacing: 0.12em;
}
.nwcompat-gamepad .nwcompat-visual-editor .visual-editor-group {
    display: flex;
    flex-direction: column;
    gap: 7px;
    width: 100%;
}
.nwcompat-gamepad .nwcompat-visual-editor .visual-editor-label {
    color: #A8C9B5;
    font-size: 11px;
    font-weight: 700;
    letter-spacing: 0.07em;
}
.nwcompat-gamepad .nwcompat-visual-editor input[type="range"] {
    display: block;
    width: 100%;
    min-height: 36px;
    margin: 0;
    accent-color: #D95C59;
    pointer-events: auto;
    touch-action: none;
}
.nwcompat-gamepad .nwcompat-visual-editor button {
    min-height: 42px;
    padding: 9px 12px;
    border: 1px solid #A9BEDB;
    border-radius: 9px;
    background: rgba(169, 190, 219, 0.12);
    color: #F4F0E8;
    font-size: 11px;
    font-weight: 800;
    letter-spacing: 0.06em;
    pointer-events: auto;
    touch-action: manipulation;
    -webkit-tap-highlight-color: transparent;
}
.nwcompat-gamepad .nwcompat-visual-editor .visual-editor-actions {
    display: flex;
    gap: 8px;
}
.nwcompat-gamepad .nwcompat-visual-editor .visual-editor-actions button {
    flex: 1;
}
.nwcompat-gamepad .nwcompat-visual-editor .visual-editor-close {
    border-color: #D95C59;
    background: #D95C59;
}
"""
marker = "/* OMORI Android Visual Enhancement: touch-safe modal layer */"
current = css.read_text(encoding="utf-8")
if marker in current:
    raise SystemExit("Visual Enhancement CSS fix already applied")
css.write_text(current.rstrip() + "\n\n" + styles, encoding="utf-8")
print("Visual Enhancement modal interaction fix applied.")
