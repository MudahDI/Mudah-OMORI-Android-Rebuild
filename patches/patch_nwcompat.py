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

        gamepadEditor.appendChild(editorHint);

        const gridButton = document.createElement("button");
        gridButton.type = "button";
        gridButton.className = "editor-secondary";
        let gridEnabled = false;
        gridButton.textContent = "GRID: OFF";
        gridButton.addEventListener("click", () => {
            gridEnabled = !gridEnabled;
            gamepadRoot.classList.toggle("show-grid", gridEnabled);
            gridButton.textContent = gridEnabled ? "GRID: ON" : "GRID: OFF";
        });
        gamepadEditor.appendChild(gridButton);

        const resetButton = document.createElement("button");
        resetButton.type = "button";
        resetButton.className = "editor-secondary";
        resetButton.textContent = "RESET TO DEFAULT";
        resetButton.addEventListener("click", () => {
            const defaults = {
                "pad-left": { x: 16, y: 64 },
                "pad-right": { x: 16, y: 64 },
                "trigger-left": { x: 24, y: 8 },
                "trigger-right": { x: 24, y: 8 },
            };
            for (const draggable of Draggable.draggables) {
                const inset = defaults[draggable.el.id];
                if (!inset) continue;
                draggable.options.inset = { ...inset };
                const anchor = draggable.options.anchor;
                draggable.el.style[anchor.x] = inset.x + "px";
                draggable.el.style[anchor.y] = inset.y + "px";
            }
            sizeSlider.value = "60";
            gamepadRoot.style.setProperty("--nwcompat-gamepad-button-size", "60px");
            sizeLabel.textContent = "BUTTON SIZE · 60px";
            opacitySlider.value = "0.82";
            gamepadRoot.style.setProperty("--retro-opacity", "0.82");
            opacityLabel.textContent = "BUTTON OPACITY · 82%";
            gridEnabled = false;
            gamepadRoot.classList.remove("show-grid");
            gridButton.textContent = "GRID: OFF";
        });
        gamepadEditor.appendChild(resetButton);""",
)

replace_once(
    "patches/common/gamepad.js",
    '        saveButton.textContent = "Save";',
    '        saveButton.className = "editor-save";\n        saveButton.textContent = "SAVE LAYOUT";',
)

replace_once(
    "patches/common/gamepad.js",
    "        const initialButtonSize = nwcompat.savedData.gamepad.buttonSize || 60;",
    "        const initialButtonSize = nwcompat.savedData.gamepad.buttonSize || 60;\n        const initialOpacity = nwcompat.savedData.gamepad.opacity ?? 0.82;",
)

replace_once(
    "patches/common/gamepad.js",
    '        gamepadRoot.style.setProperty("--nwcompat-gamepad-button-size", `${initialButtonSize}px`);',
    '        gamepadRoot.style.setProperty("--nwcompat-gamepad-button-size", `${initialButtonSize}px`);\n        gamepadRoot.style.setProperty("--retro-opacity", initialOpacity);',
)

replace_once(
    "patches/common/gamepad.js",
    "        gamepadEditor.appendChild(sizeSlider);",
    """        gamepadEditor.appendChild(sizeSlider);

        const opacityLabel = document.createElement("div");
        opacityLabel.className = "editor-label";
        opacityLabel.textContent = `BUTTON OPACITY · ${Math.round(initialOpacity * 100)}%`;
        gamepadEditor.appendChild(opacityLabel);

        const opacitySlider = document.createElement("input");
        opacitySlider.type = "range";
        opacitySlider.className = "editor-slider";
        opacitySlider.min = "0.25";
        opacitySlider.max = "1";
        opacitySlider.step = "0.05";
        opacitySlider.value = initialOpacity;
        opacitySlider.addEventListener("input", (e) => {
            const opacity = Number(e.target.value);
            gamepadRoot.style.setProperty("--retro-opacity", opacity);
            opacityLabel.textContent = `BUTTON OPACITY · ${Math.round(opacity * 100)}%`;
        });
        gamepadEditor.appendChild(opacitySlider);""",
)

replace_once(
    "patches/common/gamepad.js",
    "            nwcompat.savedData.gamepad.buttonSize = parseInt(sizeSlider.value, 10);",
    """            nwcompat.savedData.gamepad.buttonSize = parseInt(sizeSlider.value, 10);
            nwcompat.savedData.gamepad.opacity = Number(opacitySlider.value);
            gridEnabled = false;
            gamepadRoot.classList.remove("show-grid");
            gridButton.textContent = "GRID: OFF";""",
)


replace_once(
    "patches/common/gamepad.js",
    '                style: "round",',
    '                style: id === "pad-left" ? "square" : "round",',
)

replace_once(
    "patches/common/gamepad.js",
    '        makeTrigger("trigger-right", { x: "right", y: "top" }, "RB", 5);',
    '''        makeTrigger("trigger-right", { x: "right", y: "top" }, "RB", 5);

        const visibilityToggle = document.createElement("button");
        visibilityToggle.className = "controls-visibility";
        visibilityToggle.type = "button";
        visibilityToggle.setAttribute("aria-label", "Hide touch controls");
        visibilityToggle.innerHTML = '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M2.5 12s3.4-6 9.5-6 9.5 6 9.5 6-3.4 6-9.5 6-9.5-6-9.5-6Z"/><circle cx="12" cy="12" r="2.7"/></svg>';
        visibilityToggle.addEventListener("click", () => {
            TouchInput._toggleTouchInput();
            const hidden = !TouchInput._touchInputEnabled;
            visibilityToggle.setAttribute("aria-label", hidden ? "Show touch controls" : "Hide touch controls");
            visibilityToggle.classList.toggle("is-hidden", hidden);
        });
        gamepadRoot.appendChild(visibilityToggle);''',
)

replace_once(
    "patches/common/gamepad.js",
    '''        TouchInput._toggleTouchInput = function () {
            this._touchInputEnabled = !this._touchInputEnabled;
        };''',
    '''        TouchInput._toggleTouchInput = function () {
            this._touchInputEnabled = !this._touchInputEnabled;
            gamepadRoot.classList.toggle("controls-hidden", !this._touchInputEnabled);
        };''',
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

.nwcompat-gamepad .editor-secondary {
    min-width: 160px;
    padding: 10px 20px;
    border: 1px solid #A9BEDB;
    border-radius: 10px;
    background: rgba(169, 190, 219, 0.12);
    color: #F4F0E8;
    font: 700 12px sans-serif;
    letter-spacing: 0.06em;
}

.nwcompat-gamepad.show-grid {
    background-color: rgba(32, 35, 43, 0.18);
    background-image:
        linear-gradient(rgba(244, 240, 232, 0.24) 1px, transparent 1px),
        linear-gradient(90deg, rgba(244, 240, 232, 0.24) 1px, transparent 1px);
    background-size: 32px 32px;
    background-position: center center;
}
"""

css.write_text(source, encoding="utf-8")

retro_css = """
.nwcompat-gamepad {
    --nwcompat-gamepad-button-size: 60px;
    --retro-opacity: 0.82;
    --retro-fill: rgba(35, 38, 44, var(--retro-opacity));
    --retro-edge: rgba(224, 226, 230, 0.78);
    --retro-text: #e5e6e8;
}
.nwcompat-gamepad .pad-wrap { filter: drop-shadow(0 3px 5px rgba(0,0,0,.35)); }
.nwcompat-gamepad .button {
    background: var(--retro-fill);
    color: var(--retro-text);
    outline: 2px solid var(--retro-edge);
    outline-offset: -3px;
    font-family: monospace;
    font-weight: 700;
    text-shadow: 0 1px 2px #000;
    box-shadow: inset 0 1px 0 rgba(255,255,255,.12), 0 2px 0 rgba(0,0,0,.45);
}
.nwcompat-gamepad .button.round { border-radius: 34%; }
.nwcompat-gamepad .button.square { border-radius: 9px; }
.nwcompat-gamepad .button.active {
    color: #202228;
    background: #d9dce0;
    outline-color: #fff;
    transform: translateY(1px);
    box-shadow: inset 0 1px 3px rgba(0,0,0,.3);
}
.nwcompat-gamepad #pad-left .button,
.nwcompat-gamepad #pad-right .button {
    color: #e1e3e6;
    background: rgba(42,45,51,.86);
}
.nwcompat-gamepad #pad-left .button { font-size: 145%; }
.nwcompat-gamepad .controls-visibility {
    position: absolute; right: 12px; bottom: 12px;
    width: 34px; height: 34px; display: grid;
    place-items: center; padding: 7px;
    border: 1px solid var(--retro-edge); border-radius: 8px;
    color: #e5e6e8; background: rgba(35,38,44,.78);
    pointer-events: auto; z-index: 2;
}
.nwcompat-gamepad .controls-visibility svg {
    width: 100%; height: 100%; fill: none;
    stroke: currentColor; stroke-width: 1.7;
    stroke-linecap: round; stroke-linejoin: round;
}
.nwcompat-gamepad .controls-visibility.is-hidden { opacity: .58; }
.nwcompat-gamepad.controls-hidden .pad-wrap,
.nwcompat-gamepad.controls-hidden .fps-indicator { visibility: hidden; }
"""
css.write_text(css.read_text(encoding="utf-8") + retro_css, encoding="utf-8")
print("NWCompat Android patch applied with source validation.")
