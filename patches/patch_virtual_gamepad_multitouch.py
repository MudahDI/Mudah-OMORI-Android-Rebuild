#!/usr/bin/env python3
"""Fix pointer-specific release and shared-button state in NWCompat virtual gamepad."""
from pathlib import Path
import sys

path = Path(sys.argv[1] if len(sys.argv) > 1 else "nwcompat/node/virtual-gamepad.js")
if not path.is_file():
    raise SystemExit(f"NWCompat virtual gamepad source not found: {path}")

source = path.read_text(encoding="utf-8")
marker = "// MudahDI: preserve a button while any pointer still holds it"
if marker in source:
    raise SystemExit("Virtual gamepad multi-touch patch already applied")

def replace_once(old, new, label):
    global source
    count = source.count(old)
    if count != 1:
        raise SystemExit(f"Expected one {label} block, found {count}; refusing an unsafe patch")
    source = source.replace(old, new)

replace_once(
    '''        this.root.addEventListener("pointerup", this._onPointerEnd);
        this.root.addEventListener("pointercancel", this._onPointerEnd);''',
    '''        this.root.addEventListener("pointerup", this._onPointerEnd);
        this.root.addEventListener("pointercancel", this._onPointerEnd);
        this.root.addEventListener("lostpointercapture", this._onPointerEnd);''',
    "Pad pointer-end listeners"
)

old_pad = '''    #release(button, pointerId) {
        button.classList.remove("active");
        if (pointerId != null) this.active.delete(pointerId);

        const index = this.options.buttons[button.id].index;
        VirtualGamepad.instance.buttons[index].pressed = false;
    }'''
new_pad = '''    #release(button, pointerId) {
        if (pointerId != null) {
            if (this.active.get(pointerId) !== button) return;
            this.active.delete(pointerId);
        }

        // MudahDI: preserve a button while any pointer still holds it
        const stillPressed = Array.from(this.active.values()).includes(button);
        button.classList.toggle("active", stillPressed);

        const index = this.options.buttons[button.id].index;
        VirtualGamepad.instance.buttons[index].pressed = stillPressed;
    }'''
replace_once(old_pad, new_pad, "Pad release")

button_anchor = '''        this.activePointers = new Set(); // pointerIds currently pressing this button

        this._onPointerDown'''
button_replacement = '''        this.activePointers = new Set(); // pointerIds currently pressing this button

        this._onPointerDown'''
replace_once(button_anchor, button_replacement, "Button pointer tracking anchor")
# Add lost-capture to the Button's own listener set, not Draggable's listener set.
button_start = source.index("class Button {")
before, button_source = source[:button_start], source[button_start:]
replace_button_listeners = '''        this.el.addEventListener("pointerup", this._onPointerEnd);
        this.el.addEventListener("pointercancel", this._onPointerEnd);'''
if button_source.count(replace_button_listeners) != 1:
    raise SystemExit("Expected one Button pointer-end listener block")
button_source = button_source.replace(replace_button_listeners, replace_button_listeners + '''
        this.el.addEventListener("lostpointercapture", this._onPointerEnd);''')
old_button_release = '''    #release(id) {
        if (!this.activePointers.has(id)) return;
        this.activePointers.delete(id);
        this.#updateActiveClass();

        VirtualGamepad.instance.buttons[this.options.index].pressed = false;
    }'''
new_button_release = '''    #release(id) {
        if (!this.activePointers.has(id)) return;
        this.activePointers.delete(id);
        this.#updateActiveClass();

        // MudahDI: another finger may still be holding this same button.
        VirtualGamepad.instance.buttons[this.options.index].pressed = this.activePointers.size > 0;
    }'''
if button_source.count(old_button_release) != 1:
    raise SystemExit("Expected one Button release block")
button_source = button_source.replace(old_button_release, new_button_release)
source = before + button_source

path.write_text(source, encoding="utf-8")
print(f"Patched pointer-specific multi-touch release in {path}")
