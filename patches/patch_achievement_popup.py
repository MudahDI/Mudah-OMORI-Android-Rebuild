#!/usr/bin/env python3
"""Apply a focused, idempotence-checked style override to NWCompat's own toast."""
from pathlib import Path
import sys

css_path = Path(sys.argv[1] if len(sys.argv) > 1 else "nwcompat/nwcompat.css")
if not css_path.is_file():
    raise SystemExit(f"NWCompat stylesheet not found: {css_path}")

source = css_path.read_text(encoding="utf-8")
marker = "/* MudahDI: OMORI achievement toast — top center */"
if marker in source:
    raise SystemExit("Achievement popup style patch already applied")

source += r"""

/* MudahDI: OMORI achievement toast — top center */
.nwcompat-gamepad {
    box-sizing: border-box !important;
    padding-top: max(env(safe-area-inset-top, 0px), var(--omori-safe-area-top, 0px)) !important;
    padding-right: max(env(safe-area-inset-right, 0px), var(--omori-safe-area-right, 0px)) !important;
    padding-bottom: max(env(safe-area-inset-bottom, 0px), var(--omori-safe-area-bottom, 0px)) !important;
    padding-left: max(env(safe-area-inset-left, 0px), var(--omori-safe-area-left, 0px)) !important;
}

.nwcompat-achievement-area {
    position: fixed !important;
    top: calc(max(env(safe-area-inset-top, 0px), var(--omori-safe-area-top, 0px)) + 14px) !important;
    right: auto !important;
    bottom: auto !important;
    left: 50% !important;
    transform: translateX(-50%) !important;
    display: flex !important;
    flex-direction: column !important;
    align-items: center !important;
    gap: 8px !important;
    width: min(560px, calc(100vw - max(env(safe-area-inset-left, 0px), var(--omori-safe-area-left, 0px)) - max(env(safe-area-inset-right, 0px), var(--omori-safe-area-right, 0px)) - 32px)) !important;
    max-height: 42vh !important;
    overflow: visible !important;
    z-index: 2147483000 !important;
    pointer-events: none !important;
}

.nwcomapt-achievement {
    box-sizing: border-box !important;
    display: flex !important;
    align-items: center !important;
    gap: 14px !important;
    width: 100% !important;
    min-height: 82px !important;
    height: auto !important;
    margin: 0 !important;
    padding: 12px 16px !important;
    overflow: hidden !important;
    border: 1px solid rgba(226, 190, 143, .58) !important;
    border-left: 4px solid #d95c59 !important;
    border-radius: 10px !important;
    background: linear-gradient(135deg, rgba(35, 32, 43, .98), rgba(14, 17, 24, .98)) !important;
    box-shadow: 0 10px 28px rgba(0, 0, 0, .48), inset 0 1px 0 rgba(255, 255, 255, .08) !important;
    animation: mudahAchievementDrop 5s cubic-bezier(.22, 1, .36, 1) both !important;
}

.nwcompat-achievement-icon {
    box-sizing: border-box !important;
    float: none !important;
    flex: 0 0 52px !important;
    width: 52px !important;
    height: 52px !important;
    margin: 0 !important;
    border: 1px solid rgba(255, 255, 255, .18) !important;
    border-radius: 6px !important;
    background-size: cover !important;
    background-position: center !important;
}

.nwcompat-achievement-text {
    display: flex !important;
    flex: 1 1 auto !important;
    flex-direction: column !important;
    justify-content: center !important;
    min-width: 0 !important;
    height: auto !important;
    gap: 4px !important;
}

.nwcompat-achievement-text > div {
    min-width: 0 !important;
    font-family: Arial, sans-serif !important;
    overflow-wrap: anywhere !important;
    white-space: normal !important;
}

.nwcompat-achievement-name {
    color: #fff8ef !important;
    font-size: 14px !important;
    font-weight: 700 !important;
    line-height: 1.3 !important;
}

.nwcompat-achievement-desc {
    color: #c4c0ca !important;
    font-size: 11px !important;
    line-height: 1.35 !important;
}

@keyframes mudahAchievementDrop {
    0% { opacity: 0; transform: translateY(-18px) scale(.985); }
    8% { opacity: 1; transform: translateY(0) scale(1); }
    90% { opacity: 1; transform: translateY(0) scale(1); }
    100% { opacity: 0; transform: translateY(-10px) scale(.99); }
}

@media (max-width: 420px) {
    .nwcomapt-achievement {
        gap: 10px !important;
        padding: 10px 12px !important;
    }
    .nwcompat-achievement-icon {
        flex-basis: 44px !important;
        width: 44px !important;
        height: 44px !important;
    }
    .nwcompat-achievement-name { font-size: 13px !important; }
}
"""
css_path.write_text(source, encoding="utf-8")
print(f"Applied top-center achievement popup styles to {css_path}")
