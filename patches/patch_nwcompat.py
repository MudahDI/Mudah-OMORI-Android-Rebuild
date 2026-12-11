#!/usr/bin/env python3
from pathlib import Path
import sys

root = Path(sys.argv[1] if len(sys.argv) > 1 else "nwcompat")

def replace_once(path, old, new):
    file = root / path
    source = file.read_text(encoding="utf-8")
    count = source.count(old)
    if count != 1:
        raise SystemExit(f"Patch safety check failed for {path}: expected one match, found {count}; target={old[:180]!r}")
    file.write_text(source.replace(old, new, 1), encoding="utf-8")

replace_once(
    "patches/common/pixi.js",
    "                    resolution: 1,",
    "                    resolution: Math.min(Math.max(((nwcompat.savedData.visual && nwcompat.savedData.visual.resolutionScale) || 1), 0.5), 4),",
)

# PixiJS 6 intentionally defaults to WebGL1 on mobile because of a Chromium
# WebGL2 rendering issue (PixiJS issue 934823). NWCompat overrides that default
# to WebGL2; restore the safer mobile path for this Android WebView runtime.
replace_once(
    "patches/common/pixi.js",
    "        PIXI.settings.PREFER_ENV = PIXI.ENV.WEBGL2;",
    "        PIXI.settings.PREFER_ENV = PIXI.ENV.WEBGL; // Android WebView compatibility",
)

# Avoid NaN tile offsets while a TilingSprite texture is not yet dimensioned.
replace_once(
    "patches/common/pixi.js",
    """            this.origin.x %= this.texture.width;
            this.origin.y %= this.texture.height;

            this.tilePosition.x = Math.round(-this.origin.x);
            this.tilePosition.y = Math.round(-this.origin.y);""",
    """            const textureWidth = Number(this.texture && this.texture.width);
            const textureHeight = Number(this.texture && this.texture.height);
            this.origin.x = textureWidth > 0 && Number.isFinite(textureWidth)
                ? ((this.origin.x % textureWidth) + textureWidth) % textureWidth : 0;
            this.origin.y = textureHeight > 0 && Number.isFinite(textureHeight)
                ? ((this.origin.y % textureHeight) + textureHeight) % textureHeight : 0;

            this.tilePosition.x = Math.round(-this.origin.x);
            this.tilePosition.y = Math.round(-this.origin.y);""",
)

replace_once(
    "patches/common/gamepad.js",
    '        const { layouts, VirtualGamepad, Draggable, Pad, Button } = require("virtual-gamepad");',
    """        const { layouts, VirtualGamepad, Draggable, Pad, Button } = require("virtual-gamepad");

        // Snap after virtual-gamepad commits its final drag delta.
        const originalDraggablePointerEnd = Draggable.prototype._onPointerEnd;
        Draggable.prototype._onPointerEnd = function (event) {
            originalDraggablePointerEnd.call(this, event);
            if (!Draggable.inEditMode || !window.nwcompatGridSnapEnabled) return;
            const rect = this.el.getBoundingClientRect();
            const step = 32;
            const left = Math.max(0, Math.round(rect.left / step) * step);
            const top = Math.max(0, Math.round(rect.top / step) * step);
            const anchor = this.options.anchor;
            this.options.inset.x = anchor.x === "right" ? Math.max(0, window.innerWidth - left - rect.width) : left;
            this.options.inset.y = anchor.y === "bottom" ? Math.max(0, window.innerHeight - top - rect.height) : top;
            this.el.style[anchor.x] = this.options.inset.x + "px";
            this.el.style[anchor.y] = this.options.inset.y + "px";
        };""",
)

replace_once(
    "patches/common/gamepad.js",
    "        const initialButtonSize = nwcompat.savedData.gamepad.buttonSize || 56;",
    "        const initialButtonSize = nwcompat.savedData.gamepad.buttonSize || 60;",
)

replace_once(
    "nwcompat.js",
    "    nwcompat.savedData.gamepad = file.gamepad || {};",
    "    nwcompat.savedData.gamepad = file.gamepad || {};\n    nwcompat.savedData.visual = file.visual || {};",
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
    """        gridButton.addEventListener("click", () => {
            gridEnabled = !gridEnabled;
            gamepadRoot.classList.toggle("show-grid", gridEnabled);
            gridButton.textContent = gridEnabled ? "GRID: ON" : "GRID: OFF";
        });""",
    """        gridButton.addEventListener("click", () => {
            gridEnabled = !gridEnabled;
            window.nwcompatGridSnapEnabled = gridEnabled;
            gamepadRoot.classList.toggle("show-grid", gridEnabled);
            gridButton.textContent = gridEnabled ? "GRID: ON · SNAP" : "GRID: OFF";
        });

""",
)

replace_once(
    "patches/common/gamepad.js",
    """            opacityLabel.textContent = "BUTTON OPACITY · 82%";
            gridEnabled = false;
            gamepadRoot.classList.remove("show-grid");
            gridButton.textContent = "GRID: OFF";""",
    """            opacityLabel.textContent = "BUTTON OPACITY · 82%";
            gridEnabled = false;
            gamepadRoot.classList.remove("show-grid");
            gridButton.textContent = "GRID: OFF";""",
)

replace_once(
    "patches/common/gamepad.js",
    """            nwcompat.savedData.gamepad.opacity = Number(opacitySlider.value);
            gridEnabled = false;
            gamepadRoot.classList.remove("show-grid");
            gridButton.textContent = "GRID: OFF";""",
    """            nwcompat.savedData.gamepad.opacity = Number(opacitySlider.value);
            gridEnabled = false;
            gamepadRoot.classList.remove("show-grid");
            gridButton.textContent = "GRID: OFF";""",
)

replace_once(
    "patches/common/gamepad.js",
    """        Input._editControls = function () {
            Draggable.inEditMode = true;
            gamepadRoot.classList.add("edit");
        };""",
    """        Input._editControls = function () {
            Draggable.inEditMode = true;
            gamepadRoot.classList.add("edit");
        };

        const visualDefaults = { resolutionScale: 1, smoothing: true, saturation: 100, contrast: 100, brightness: 100 };
        const getVisualSettings = () => ({ ...visualDefaults, ...(nwcompat.savedData.visual || {}) });
        const applyVisualSettings = (settings) => {
            nwcompat.savedData.visual = { ...settings };
            const scaleMode = settings.smoothing ? PIXI.SCALE_MODES.LINEAR : PIXI.SCALE_MODES.NEAREST;
            PIXI.settings.SCALE_MODE = scaleMode;
            Object.values(PIXI.utils.TextureCache).forEach((texture) => {
                if (texture && texture.baseTexture) {
                    texture.baseTexture.scaleMode = scaleMode;
                    texture.baseTexture.update();
                }
            });
            const renderer = Graphics._renderer;
            const renderScale = Math.min(Math.max(Number(settings.resolutionScale) || 1, 0.5), 4);
            if (renderer) {
                renderer.resolution = renderScale;
                renderer.resize(Graphics.width, Graphics.height);
            }
            const renderCanvas = Graphics._canvas || (renderer && renderer.view);
            if (renderCanvas) {
                renderCanvas.style.setProperty("filter", "saturate(" + settings.saturation + "%) contrast(" + settings.contrast + "%) brightness(" + settings.brightness + "%)", "important");
                renderCanvas.style.setProperty("will-change", "filter");
            }
        };

        Input._editVisualEnhancement = function () {
            const current = getVisualSettings();
            const overlay = document.createElement("div");
            overlay.className = "nwcompat-visual-overlay";
            const panel = document.createElement("div");
            panel.className = "nwcompat-visual-editor";
            const title = document.createElement("div");
            title.className = "visual-editor-title";
            title.textContent = "VISUAL ENHANCEMENT";
            panel.appendChild(title);

            const addSlider = (label, key, min, max, step, suffix) => {
                const group = document.createElement("label");
                group.className = "visual-editor-group";
                const heading = document.createElement("span");
                heading.className = "visual-editor-label";
                const updateHeading = () => heading.textContent = label + " · " + (key === "resolutionScale" ? Number(current[key]).toFixed(2) + "×" : current[key] + suffix);
                updateHeading();
                const slider = document.createElement("input");
                slider.type = "range";
                slider.min = String(min);
                slider.max = String(max);
                slider.step = String(step);
                slider.value = String(key === "resolutionScale" ? current[key] * 100 : current[key]);
                slider.addEventListener("input", () => {
                    current[key] = key === "resolutionScale" ? Number(slider.value) / 100 : Number(slider.value);
                    updateHeading();
                    applyVisualSettings(current);
                });
                slider.addEventListener("change", () => nwcompat.saveData());
                group.append(heading, slider);
                panel.appendChild(group);
            };

            addSlider("RENDER SCALE", "resolutionScale", 50, 400, 10, "");
            addSlider("SATURATION", "saturation", 0, 200, 5, "%");
            addSlider("CONTRAST", "contrast", 50, 150, 5, "%");
            addSlider("BRIGHTNESS", "brightness", 50, 150, 5, "%");

            const smoothing = document.createElement("button");
            smoothing.className = "visual-editor-button";
            const updateSmoothing = () => smoothing.textContent = "TEXTURE FILTER · " + (current.smoothing ? "SMOOTH" : "CRISP");
            updateSmoothing();
            smoothing.addEventListener("click", () => {
                current.smoothing = !current.smoothing;
                updateSmoothing();
                applyVisualSettings(current);
                nwcompat.saveData();
            });
            panel.appendChild(smoothing);

            const actions = document.createElement("div");
            actions.className = "visual-editor-actions";
            const reset = document.createElement("button");
            reset.className = "visual-editor-button";
            reset.textContent = "RESET DEFAULT";
            reset.addEventListener("click", () => {
                Object.assign(current, visualDefaults);
                applyVisualSettings(current);
                nwcompat.saveData();
                overlay.remove();
                Input._editVisualEnhancement();
            });
            const close = document.createElement("button");
            close.className = "visual-editor-button visual-editor-close";
            close.textContent = "CLOSE";
            close.addEventListener("click", () => { nwcompat.saveData(); overlay.remove(); });
            actions.append(reset, close);
            panel.appendChild(actions);
            overlay.appendChild(panel);
            document.body.appendChild(overlay);
        };

        window.NWCompatOpenVisualEnhancement = Input._editVisualEnhancement;
        applyVisualSettings(getVisualSettings());""",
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
    background-position: 0 0;
}

.nwcompat-gamepad .visual-editor,
.nwcompat-gamepad .visual-editor * {
    visibility: visible;
}
.nwcompat-gamepad .visual-editor {
    pointer-events: auto;
    position: absolute; z-index: 20; inset: 50% auto auto 50%;
    transform: translate(-50%, -50%);
    box-sizing: border-box; width: min(390px, calc(100vw - 32px));
    max-height: min(90vh, 620px); overflow-y: auto;
    display: flex; flex-direction: column; gap: 13px; padding: 20px;
    border: 1px solid #59616D; border-radius: 18px;
    background: rgba(32, 35, 43, 0.97); color: #F4F0E8;
    box-shadow: 0 16px 48px rgba(0,0,0,.48);
    font-family: sans-serif; pointer-events: auto;
}
.nwcompat-gamepad .visual-editor-title { color: #F4F0E8; font-size: 14px; font-weight: 800; letter-spacing: .12em; }
.nwcompat-gamepad .visual-editor-group { display: flex; flex-direction: column; gap: 6px; }
.nwcompat-gamepad .visual-editor-label { color: #A8C9B5; font-size: 11px; font-weight: 700; letter-spacing: .07em; }
.nwcompat-gamepad .visual-editor input[type=range] { width: 100%; accent-color: #D95C59; }
.nwcompat-gamepad .visual-editor-button {
    min-height: 38px; padding: 9px 12px; border: 1px solid #A9BEDB;
    border-radius: 9px; background: rgba(169,190,219,.12);
    color: #F4F0E8; font-size: 11px; font-weight: 800; letter-spacing: .06em;
}
.nwcompat-gamepad .visual-editor-actions { display: flex; gap: 8px; }
.nwcompat-gamepad .visual-editor-actions button { flex: 1; }
.nwcompat-gamepad .visual-editor-close { border-color: #D95C59; background: #D95C59; }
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

css.write_text(css.read_text(encoding="utf-8") + "/* Build 38 editor interaction overrides */\n.nwcompat-gamepad.edit { background: rgba(14,17,23,.20) !important; }\n.nwcompat-gamepad .editor {\n position:absolute !important; left:50% !important; top:50% !important;\n transform:translate(-50%,-50%) !important; width:min(360px,calc(100vw - 32px)) !important;\n height:auto !important; max-height:86vh !important; overflow-y:auto !important;\n box-sizing:border-box !important; padding:18px !important; gap:12px !important;\n border:1px solid rgba(169,190,219,.55) !important; border-radius:18px !important;\n background:rgba(32,35,43,.78) !important; backdrop-filter:blur(9px);\n -webkit-backdrop-filter:blur(9px); box-shadow:0 12px 40px rgba(0,0,0,.32) !important;\n pointer-events:auto !important; z-index:2147483000 !important;\n}\n.nwcompat-gamepad.edit .editor,.nwcompat-gamepad.edit .editor * { visibility:visible !important; }\n.nwcompat-gamepad .editor button,.nwcompat-gamepad .editor input { pointer-events:auto !important; }\n.nwcompat-visual-overlay {\n position:fixed !important; inset:0 !important; z-index:2147483647 !important;\n display:flex !important; align-items:center !important; justify-content:center !important;\n padding:16px !important; box-sizing:border-box !important;\n background:rgba(14,17,23,.28) !important; pointer-events:auto !important;\n}\n.nwcompat-visual-editor {\n position:relative !important; width:min(390px,100%) !important; max-height:88vh !important;\n overflow-y:auto !important; display:flex !important; flex-direction:column !important;\n gap:13px !important; box-sizing:border-box !important; padding:20px !important;\n border:1px solid rgba(169,190,219,.6) !important; border-radius:18px !important;\n background:rgba(32,35,43,.94) !important; color:#F4F0E8 !important;\n box-shadow:0 16px 48px rgba(0,0,0,.5) !important; font-family:sans-serif !important;\n pointer-events:auto !important;\n}\n.nwcompat-visual-editor * { pointer-events:auto !important; }\n.nwcompat-visual-editor .visual-editor-title { color:#F4F0E8; font-size:14px; font-weight:800; letter-spacing:.12em; }\n.nwcompat-visual-editor .visual-editor-group { display:flex; flex-direction:column; gap:6px; }\n.nwcompat-visual-editor .visual-editor-label { color:#A8C9B5; font-size:11px; font-weight:700; letter-spacing:.07em; }\n.nwcompat-visual-editor input[type=range] { width:100%; accent-color:#D95C59; }\n.nwcompat-visual-editor .visual-editor-button { min-height:40px; padding:9px 12px; border:1px solid #A9BEDB; border-radius:9px; background:rgba(169,190,219,.12); color:#F4F0E8; font-size:11px; font-weight:800; letter-spacing:.06em; }\n.nwcompat-visual-editor .visual-editor-actions { display:flex; gap:8px; }\n.nwcompat-visual-editor .visual-editor-actions button { flex:1; }\n.nwcompat-visual-editor .visual-editor-close { border-color:#D95C59; background:#D95C59; }\n", encoding="utf-8")


# Build 40 corrective pass: grid overlay/snap, render-scale verification, D-pad styling.
replace_once(
    "patches/common/gamepad.js",
    """        // Snap after virtual-gamepad commits its final drag delta.
        const originalDraggablePointerEnd = Draggable.prototype._onPointerEnd;
        Draggable.prototype._onPointerEnd = function (event) {
            originalDraggablePointerEnd.call(this, event);
            if (!Draggable.inEditMode || !window.nwcompatGridSnapEnabled) return;
            const rect = this.el.getBoundingClientRect();
            const step = 32;
            const left = Math.max(0, Math.round(rect.left / step) * step);
            const top = Math.max(0, Math.round(rect.top / step) * step);
            const anchor = this.options.anchor;
            this.options.inset.x = anchor.x === "right" ? Math.max(0, window.innerWidth - left - rect.width) : left;
            this.options.inset.y = anchor.y === "bottom" ? Math.max(0, window.innerHeight - top - rect.height) : top;
            this.el.style[anchor.x] = this.options.inset.x + "px";
            this.el.style[anchor.y] = this.options.inset.y + "px";
        };""",
    """        // Capture the drag pointer so release is delivered even outside the wrapper.
        const originalDraggablePointerDown = Draggable.prototype._onPointerDown;
        Draggable.prototype._onPointerDown = function (event) {
            originalDraggablePointerDown.call(this, event);
            if (Draggable.inEditMode && this._prevClientX !== null && this.el.setPointerCapture) {
                try { this.el.setPointerCapture(event.pointerId); } catch (_) {}
            }
        };

        const originalDraggablePointerEnd = Draggable.prototype._onPointerEnd;
        Draggable.prototype._onPointerEnd = function (event) {
            originalDraggablePointerEnd.call(this, event);
            if (!Draggable.inEditMode || !window.nwcompatGridSnapEnabled) return;
            const rect = this.el.getBoundingClientRect();
            const step = 32;
            const viewportWidth = document.documentElement.clientWidth || window.innerWidth;
            const viewportHeight = document.documentElement.clientHeight || window.innerHeight;
            const left = Math.max(0, Math.min(viewportWidth - rect.width, Math.round(rect.left / step) * step));
            const top = Math.max(0, Math.min(viewportHeight - rect.height, Math.round(rect.top / step) * step));
            const anchor = this.options.anchor;
            this.options.inset.x = anchor.x === "right" ? viewportWidth - left - rect.width : left;
            this.options.inset.y = anchor.y === "bottom" ? viewportHeight - top - rect.height : top;
            this.el.style[anchor.x] = this.options.inset.x + "px";
            this.el.style[anchor.y] = this.options.inset.y + "px";
        };""",
)

replace_once(
    "patches/common/gamepad.js",
    """        gridButton.addEventListener("click", () => {
            gridEnabled = !gridEnabled;
            window.nwcompatGridSnapEnabled = gridEnabled;
            gamepadRoot.classList.toggle("show-grid", gridEnabled);
            gridButton.textContent = gridEnabled ? "GRID: ON · SNAP" : "GRID: OFF";
        });""",
    """        const gridOverlay = document.createElement("div");
        gridOverlay.className = "nwcompat-grid-overlay";
        gridOverlay.hidden = true;
        document.body.appendChild(gridOverlay);
        const setGridEnabled = (enabled) => {
            gridEnabled = Boolean(enabled);
            window.nwcompatGridSnapEnabled = gridEnabled;
            gridOverlay.style.setProperty("--nwcompat-grid-line", (1 / (window.devicePixelRatio || 1)) + "px");
            gridOverlay.hidden = !gridEnabled;
            gamepadRoot.classList.toggle("show-grid", gridEnabled);
            gridButton.textContent = gridEnabled ? "GRID: ON · SNAP" : "GRID: OFF";
        };
        setGridEnabled(false);
        gridButton.addEventListener("click", () => setGridEnabled(!gridEnabled));""",
)

replace_once(
    "patches/common/gamepad.js",
    """            opacityLabel.textContent = "BUTTON OPACITY · 82%";
            gridEnabled = false;
            gamepadRoot.classList.remove("show-grid");
            gridButton.textContent = "GRID: OFF";""",
    """            opacityLabel.textContent = "BUTTON OPACITY · 82%";
            setGridEnabled(false);""",
)

replace_once(
    "patches/common/gamepad.js",
    """            nwcompat.savedData.gamepad.opacity = Number(opacitySlider.value);
            gridEnabled = false;
            gamepadRoot.classList.remove("show-grid");
            gridButton.textContent = "GRID: OFF";""",
    """            nwcompat.savedData.gamepad.opacity = Number(opacitySlider.value);
            setGridEnabled(false);""",
)

replace_once(
    "patches/common/gamepad.js",
    """            const renderer = Graphics._renderer;
            const renderScale = Math.min(Math.max(Number(settings.resolutionScale) || 1, 0.5), 4);
            if (renderer) {
                renderer.resolution = renderScale;
                renderer.resize(Graphics.width, Graphics.height);
            }
            const renderCanvas = Graphics._canvas || (renderer && renderer.view);""",
    """            const renderer = Graphics._renderer;
            const renderScale = Math.min(Math.max(Number(settings.resolutionScale) || 1, 0.5), 4);
            if (renderer) {
                // PixiJS 6 applies a new drawing-buffer density after resize().
                PIXI.settings.RESOLUTION = renderScale;
                renderer.resolution = renderScale;
                const logicalWidth = Number(Graphics.width) || renderer.screen.width;
                const logicalHeight = Number(Graphics.height) || renderer.screen.height;
                renderer.resize(logicalWidth, logicalHeight);
                window.nwcompatVisualApplied = {
                    scale: renderer.resolution,
                    width: renderer.view.width,
                    height: renderer.view.height,
                };
            } else {
                window.nwcompatVisualApplied = { scale: 1, width: 0, height: 0, pending: true };
            }
            const renderCanvas = (renderer && renderer.view) || Graphics._canvas;""",
)

replace_once(
    "patches/common/gamepad.js",
    """                const updateHeading = () => heading.textContent = label + " · " + (key === "resolutionScale" ? Number(current[key]).toFixed(2) + "×" : current[key] + suffix);""",
    """                const updateHeading = () => {
                    if (key === "resolutionScale") {
                        const active = window.nwcompatVisualApplied;
                        const dimensions = active && !active.pending ? " · " + active.width + "×" + active.height : "";
                        heading.textContent = label + " · " + Number(current[key]).toFixed(2) + "×" + dimensions;
                    } else {
                        heading.textContent = label + " · " + current[key] + suffix;
                    }
                };""",
)

replace_once(
    "patches/common/gamepad.js",
    """                    current[key] = key === "resolutionScale" ? Number(slider.value) / 100 : Number(slider.value);
                    updateHeading();
                    applyVisualSettings(current);""",
    """                    current[key] = key === "resolutionScale" ? Number(slider.value) / 100 : Number(slider.value);
                    applyVisualSettings(current);
                    updateHeading();""",
)

css.write_text(css.read_text(encoding="utf-8") + """
/* Build 40: independent grid layer stays visible above the game and below controls. */
.nwcompat-grid-overlay {
    position: fixed !important;
    inset: 0 !important;
    z-index: 99999 !important;
    pointer-events: none !important;
    background-image:
        linear-gradient(rgba(244,240,232,.34) 1px, transparent 1px),
        linear-gradient(90deg, rgba(244,240,232,.34) 1px, transparent 1px) !important;
    background-size: 32px 32px !important;
    background-position: 0 0 !important;
    opacity: .72 !important;
}
.nwcompat-grid-overlay[hidden] { display: none !important; }

/* D-pad: preserve all four original gamepad indices; change only touch appearance. */
.nwcompat-gamepad #pad-left .pad {
    position: relative !important;
    display: inline-grid !important;
    grid-template-columns: repeat(3, var(--nwcompat-gamepad-button-size)) !important;
    grid-template-rows: repeat(3, var(--nwcompat-gamepad-button-size)) !important;
    gap: 2px !important;
    padding: 7px !important;
    border: 1px solid rgba(169,190,219,.48) !important;
    border-radius: 22px !important;
    background: linear-gradient(145deg, rgba(169,190,219,.20), rgba(32,35,43,.90)) !important;
    box-shadow: 0 8px 22px rgba(0,0,0,.30), inset 0 1px 0 rgba(255,255,255,.16) !important;
}
.nwcompat-gamepad #pad-left .pad > div:nth-child(5) {
    border: 1px solid rgba(244,240,232,.28);
    border-radius: 9px;
    background: radial-gradient(circle at 35% 30%, rgba(169,190,219,.48), rgba(32,35,43,.96) 72%);
    box-shadow: inset 0 1px 3px rgba(0,0,0,.48), 0 1px 0 rgba(255,255,255,.08);
}
.nwcompat-gamepad #pad-left .button {
    box-sizing: border-box !important;
    width: var(--nwcompat-gamepad-button-size) !important;
    height: var(--nwcompat-gamepad-button-size) !important;
    margin: 0 !important;
    border: 1px solid rgba(244,240,232,.34) !important;
    outline: 0 !important;
    background: linear-gradient(145deg, rgba(65,72,84,.96), rgba(32,35,43,.98)) !important;
    color: transparent !important;
    text-shadow: none !important;
    box-shadow: inset 0 1px 0 rgba(255,255,255,.14), inset 0 -2px 3px rgba(0,0,0,.26), 0 2px 4px rgba(0,0,0,.22) !important;
}
.nwcompat-gamepad #pad-left #up { border-radius: 12px 12px 4px 4px !important; }
.nwcompat-gamepad #pad-left #down { border-radius: 4px 4px 12px 12px !important; }
.nwcompat-gamepad #pad-left #left { border-radius: 12px 4px 4px 12px !important; }
.nwcompat-gamepad #pad-left #right { border-radius: 4px 12px 12px 4px !important; }
.nwcompat-gamepad #pad-left .button.active {
    background: linear-gradient(145deg, #A9BEDB, #829CBF) !important;
    border-color: #F4F0E8 !important;
    box-shadow: inset 0 2px 4px rgba(0,0,0,.24), 0 0 0 1px rgba(244,240,232,.16) !important;
    transform: scale(.96) !important;
}
.nwcompat-gamepad.edit #pad-left .pad {
    filter: drop-shadow(0 0 5px rgba(169,190,219,.22));
}
""", encoding="utf-8")


# Build 41: crisp grid, previous circular controls, and working opacity.
css.write_text(css.read_text(encoding="utf-8") + """
.nwcompat-gamepad.edit { backdrop-filter:none !important; -webkit-backdrop-filter:none !important; }
.nwcompat-grid-overlay {
  background-image:
    linear-gradient(rgba(244,240,232,.48) var(--nwcompat-grid-line,1px), transparent var(--nwcompat-grid-line,1px)),
    linear-gradient(90deg,rgba(244,240,232,.48) var(--nwcompat-grid-line,1px),transparent var(--nwcompat-grid-line,1px)) !important;
  background-size:32px 32px !important; background-position:0 0 !important;
  image-rendering:pixelated !important; opacity:.82 !important;
}
/* Return to the previous simple four-circle D-pad. */
.nwcompat-gamepad #pad-left .pad {
  display:inline-grid !important; grid-template-columns:repeat(3,auto) !important;
  grid-template-rows:repeat(3,auto) !important; gap:0 !important;
  padding:0 !important; border:0 !important; border-radius:0 !important;
  background:transparent !important; box-shadow:none !important;
}
.nwcompat-gamepad #pad-left .pad > div:nth-child(5) {
  border:0 !important; border-radius:0 !important; background:transparent !important; box-shadow:none !important;
}
.nwcompat-gamepad .button {
  background:rgba(32,35,43,.78) !important; color:#F4F0E8 !important;
  outline:2px solid rgba(244,240,232,.58) !important; outline-offset:-2px !important;
  text-shadow:0 1px 3px rgba(0,0,0,.55) !important;
  box-shadow:0 3px 10px rgba(0,0,0,.24),inset 0 1px 0 rgba(255,255,255,.12) !important;
  opacity:var(--retro-opacity,.82) !important;
}
.nwcompat-gamepad #pad-left .button {
  border-radius:50% !important; background:rgba(32,35,43,.78) !important;
  color:#C8D7E8 !important; font-size:145% !important;
}
.nwcompat-gamepad .button.round { border-radius:50% !important; }
.nwcompat-gamepad .button.square { border-radius:27% !important; }
.nwcompat-gamepad .button.active {
  transform:scale(.94) !important; color:#20232B !important;
  background:#A8C9B5 !important; outline-color:#F4F0E8 !important;
}
""", encoding="utf-8")


# Build 49: adjustable grid spacing and matching snap distance.
replace_once(
    "patches/common/gamepad.js",
    "            const step = 32;",
    "            const step = Math.max(16, Math.min(96, Number(window.nwcompatGridSize) || 32));",
)

replace_once(
    "patches/common/gamepad.js",
    "        const initialOpacity = nwcompat.savedData.gamepad.opacity ?? 0.82;",
    "        const initialOpacity = nwcompat.savedData.gamepad.opacity ?? 0.82;\n        const initialGridSize = Math.max(16, Math.min(96, Number(nwcompat.savedData.gamepad.gridSize) || 32));",
)

replace_once(
    "patches/common/gamepad.js",
    '            gridOverlay.style.setProperty("--nwcompat-grid-line", (1 / (window.devicePixelRatio || 1)) + "px");',
    '            gridOverlay.style.setProperty("--nwcompat-grid-line", (1 / (window.devicePixelRatio || 1)) + "px");\n            gridOverlay.style.setProperty("--nwcompat-grid-size", gridSize + "px");',
)

replace_once(
    "patches/common/gamepad.js",
    """            gridButton.textContent = gridEnabled ? "GRID: ON · SNAP" : "GRID: OFF";
        };
        setGridEnabled(false);
        gridButton.addEventListener("click", () => setGridEnabled(!gridEnabled));""",
    """            gridButton.textContent = gridEnabled ? "GRID: ON · SNAP" : "GRID: OFF";
        };
        let gridSize = initialGridSize;
        window.nwcompatGridSize = gridSize;
        const gridSizeLabel = document.createElement("div");
        gridSizeLabel.className = "editor-label";
        gridSizeLabel.textContent = "GRID SIZE · " + gridSize + "px";
        gamepadEditor.appendChild(gridSizeLabel);
        const gridSizeSlider = document.createElement("input");
        gridSizeSlider.type = "range";
        gridSizeSlider.className = "editor-slider";
        gridSizeSlider.min = "16";
        gridSizeSlider.max = "96";
        gridSizeSlider.step = "4";
        gridSizeSlider.value = String(gridSize);
        gridSizeSlider.addEventListener("input", () => {
            gridSize = Number(gridSizeSlider.value);
            window.nwcompatGridSize = gridSize;
            gridSizeLabel.textContent = "GRID SIZE · " + gridSize + "px";
            gridOverlay.style.setProperty("--nwcompat-grid-size", gridSize + "px");
        });
        gridSizeSlider.addEventListener("change", () => {
            nwcompat.savedData.gamepad.gridSize = gridSize;
            nwcompat.saveData();
        });
        gamepadEditor.appendChild(gridSizeSlider);
        setGridEnabled(false);
        gridButton.addEventListener("click", () => setGridEnabled(!gridEnabled));""",
)

replace_once(
    "patches/common/gamepad.js",
    "            nwcompat.savedData.gamepad.opacity = Number(opacitySlider.value);",
    "            nwcompat.savedData.gamepad.opacity = Number(opacitySlider.value);\n            nwcompat.savedData.gamepad.gridSize = gridSize;",
)

replace_once(
    "patches/common/gamepad.js",
    '            opacityLabel.textContent = "BUTTON OPACITY · 82%";',
    '            opacityLabel.textContent = "BUTTON OPACITY · 82%";\n            gridSize = 32;\n            gridSizeSlider.value = "32";\n            window.nwcompatGridSize = 32;\n            gridOverlay.style.setProperty("--nwcompat-grid-size", "32px");\n            gridSizeLabel.textContent = "GRID SIZE · 32px";',
)

replace_once(
    "nwcompat.css",
    "  background-size:32px 32px !important; background-position:0 0 !important;",
    "  background-size:var(--nwcompat-grid-size,32px) var(--nwcompat-grid-size,32px) !important; background-position:0 0 !important;",
)
