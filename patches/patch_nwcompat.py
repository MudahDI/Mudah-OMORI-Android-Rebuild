#!/usr/bin/env python3
from pathlib import Path
import sys

root = Path(sys.argv[1] if len(sys.argv) > 1 else "nwcompat")

def replace_once(path, old, new):
    file = root / path
    source = file.read_text(encoding="utf-8")
    count = source.count(old)
    if count != 1:
        raise SystemExit(f"Patch safety check failed for {path}: expected one match, found {count}")
    file.write_text(source.replace(old, new, 1), encoding="utf-8")

replace_once(
    "patches/common/pixi.js",
    "                    resolution: 1,",
    "                    resolution: Math.min(Math.max(window.devicePixelRatio || 1, 1), 2),",
)

replace_once(
    "patches/common/gamepad.js",
    "        const initialButtonSize = nwcompat.savedData.gamepad.buttonSize || 56;",
    "        const initialButtonSize = nwcompat.savedData.gamepad.buttonSize || 60;",
)

replace_once(
    "patches/common/gamepad.js",
    """        const gamepadEditor = document.createElement("div");
        gamepadEditor.className = "editor";
        gamepadRoot.appendChild(gamepadEditor);""",
    """        const gamepadEditor = document.createElement("div");
        gamepadEditor.className = "editor";
        gamepadRoot.appendChild(gamepadEditor);

        const editorTitle = document.createElement("div");
        editorTitle.className = "editor-title";
        editorTitle.textContent = "TOUCH CONTROL SETUP";
        gamepadEditor.appendChild(editorTitle);

        const sizeLabel = document.createElement("div");
        sizeLabel.className = "editor-label";
        sizeLabel.textContent = `BUTTON SIZE · ${initialButtonSize}px`;
        gamepadEditor.appendChild(sizeLabel);""",
)

replace_once(
    "patches/common/gamepad.js",
    """        const sizeSlider = document.createElement("input");
        sizeSlider.type = "range";
        sizeSlider.min = "32";
        sizeSlider.max = "64";
        sizeSlider.value = initialButtonSize;
        sizeSlider.addEventListener("input", (e) => {
            const size = e.target.value;
            gamepadRoot.style.setProperty("--nwcompat-gamepad-button-size", `${size}px`);
        });
        gamepadEditor.appendChild(sizeSlider);""",
    """        const sizeSlider = document.createElement("input");
        sizeSlider.type = "range";
        sizeSlider.className = "editor-slider";
        sizeSlider.min = "32";
        sizeSlider.max = "80";
        sizeSlider.value = initialButtonSize;
        sizeSlider.addEventListener("input", (e) => {
            const size = e.target.value;
            gamepadRoot.style.setProperty("--nwcompat-gamepad-button-size", `${size}px`);
            sizeLabel.textContent = `BUTTON SIZE · ${size}px`;
        });
        gamepadEditor.appendChild(sizeSlider);

        const editorHint = document.createElement("div");
        editorHint.className = "editor-hint";
        editorHint.textContent = "Drag the controls to reposition them.";
        gamepadEditor.appendChild(editorHint);""",
)

replace_once(
    "patches/common/gamepad.js",
    '        saveButton.textContent = "Save";',
    '        saveButton.className = "editor-save";\n        saveButton.textContent = "SAVE LAYOUT";',
)

replace_once(
    "patches/common/gamepad.js",
    '                style: "round",',
    '                style: id === "pad-left" ? "square" : "round",',
)

replace_once(
    "patches/common/gamepad.js",
    """        const dpadButtons = {
            up: { index: 12, label: "" },
            down: { index: 13, label: "" },
            left: { index: 14, label: "" },
            right: { index: 15, label: "" },
        };""",
    """        const dpadButtons = {
            up: { index: 12, label: "↑" },
            down: { index: 13, label: "↓" },
            left: { index: 14, label: "←" },
            right: { index: 15, label: "→" },
        };""",
)

css = root / "nwcompat.css"
source = css.read_text(encoding="utf-8")
marker = "/* OMORI-inspired mobile controls */"
if marker in source:
    raise SystemExit("Patch safety check failed: mobile control styles already exist")
source += """

/* OMORI-inspired mobile controls */
.nwcompat-gamepad {
    --nwcompat-gamepad-button-size: 60px;
}

.nwcompat-gamepad.edit {
    background: rgba(14, 17, 23, 0.78);
    backdrop-filter: blur(4px);
}

.nwcompat-gamepad .button {
    box-sizing: border-box;
    background: rgba(32, 35, 43, 0.78);
    color: #F4F0E8;
    outline-color: rgba(244, 240, 232, 0.58);
    outline-width: 2px;
    font-weight: 700;
    text-shadow: 0 1px 3px rgba(0, 0, 0, 0.55);
    box-shadow: 0 3px 10px rgba(0, 0, 0, 0.24), inset 0 1px 0 rgba(255, 255, 255, 0.12);
    transition: transform 90ms ease, background-color 90ms ease, outline-color 90ms ease;
}

.nwcompat-gamepad .button.round {
    border-radius: 50%;
}

.nwcompat-gamepad .button.square {
    border-radius: 27%;
}

.nwcompat-gamepad .button.active {
    transform: scale(0.94);
    color: #20232B;
    background: #A8C9B5;
    outline-color: #F4F0E8;
    box-shadow: 0 1px 4px rgba(0, 0, 0, 0.3), inset 0 1px 2px rgba(0, 0, 0, 0.12);
}

.nwcompat-gamepad #pad-left .button {
    background: rgba(32, 35, 43, 0.84);
    outline-color: rgba(200, 215, 232, 0.62);
    color: #C8D7E8;
    font-size: 145%;
}

.nwcompat-gamepad #pad-right #down {
    color: #A8C9B5;
    outline-color: rgba(168, 201, 181, 0.8);
}

.nwcompat-gamepad #pad-right #right {
    color: #E8A6A6;
    outline-color: rgba(232, 166, 166, 0.8);
}

.nwcompat-gamepad #pad-right #left {
    color: #A9BEDB;
    outline-color: rgba(169, 190, 219, 0.8);
}

.nwcompat-gamepad #pad-right #up {
    color: #F0D49A;
    outline-color: rgba(240, 212, 154, 0.8);
}

.nwcompat-gamepad #pad-right .button.active {
    color: #20232B;
    background: #F4F0E8;
    outline-color: #FFFFFF;
}

.nwcompat-gamepad .editor {
    box-sizing: border-box;
    width: min(360px, calc(100% - 40px));
    height: auto;
    padding: 24px;
    gap: 14px;
    background: #20232B;
    color: #F4F0E8;
    border: 1px solid #59616D;
    border-radius: 20px;
    box-shadow: 0 16px 48px rgba(0, 0, 0, 0.45);
}

.nwcompat-gamepad .editor-title {
    color: #F4F0E8;
    font: 700 14px/1.3 sans-serif;
    letter-spacing: 0.12em;
}

.nwcompat-gamepad .editor-label {
    width: 100%;
    color: #A8C9B5;
    font: 700 11px/1.4 sans-serif;
    letter-spacing: 0.08em;
}

.nwcompat-gamepad .editor-slider {
    width: 100%;
    accent-color: #D95C59;
}

.nwcompat-gamepad .editor-hint {
    color: #C8D7E8;
    font: 12px/1.4 sans-serif;
}

.nwcompat-gamepad .editor-save {
    min-width: 160px;
    padding: 12px 24px;
    border: 0;
    border-radius: 12px;
    background: #D95C59;
    color: #FFFFFF;
    font: 700 13px sans-serif;
    letter-spacing: 0.08em;
}

.nwcompat-gamepad .editor-save:active {
    background: #B94B49;
    transform: scale(0.98);
}
"""
css.write_text(source, encoding="utf-8")
print("NWCompat Android patch applied with source validation.")
