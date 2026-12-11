#!/usr/bin/env python3
from pathlib import Path
import sys

root = Path(sys.argv[1] if len(sys.argv) > 1 else "nwcompat")
marker = "<!-- OMORI Android fixed 60 FPS frame pacing -->"
shim = """<!-- OMORI Android fixed 60 FPS frame pacing -->
<script type="text/javascript">
(function () {
    "use strict";
    var nativeRequestAnimationFrame = window.requestAnimationFrame.bind(window);
    var interval = 1000 / 60;
    var accumulator = interval;
    var lastNativeTimestamp = 0;
    var nextCallbackId = 1;
    var callbacks = new Map();
    var scheduledFrame = 0;

    function dispatchFrame(timestamp) {
        scheduledFrame = 0;
        if (lastNativeTimestamp !== 0) {
            var elapsed = Math.max(0, timestamp - lastNativeTimestamp);
            accumulator = Math.min(interval, accumulator + elapsed);
        }
        lastNativeTimestamp = timestamp;

        if (accumulator >= interval - 0.25) {
            accumulator = Math.max(0, accumulator - interval);
            var pendingIds = Array.from(callbacks.keys());
            pendingIds.forEach(function (id) {
                var callback = callbacks.get(id);
                if (!callback) return;
                callbacks.delete(id);
                try {
                    callback(timestamp);
                } catch (error) {
                    setTimeout(function () { throw error; }, 0);
                }
            });
        }

        if (callbacks.size && !scheduledFrame) {
            scheduledFrame = nativeRequestAnimationFrame(dispatchFrame);
        }
    }

    window.requestAnimationFrame = function (callback) {
        var id = nextCallbackId++;
        callbacks.set(id, callback);
        if (!scheduledFrame) {
            scheduledFrame = nativeRequestAnimationFrame(dispatchFrame);
        }
        return id;
    };

    window.cancelAnimationFrame = function (id) {
        callbacks.delete(id);
    };
})();
</script>
"""

for name in ("index.html", "index-oneloader.html"):
    path = root / name
    source = path.read_text(encoding="utf-8")
    if marker in source:
        continue
    insertion = source.find("<script")
    if insertion < 0:
        insertion = source.lower().find("</head>")
    if insertion < 0:
        raise SystemExit(f"Could not find a safe script insertion point in {name}")
    source = source[:insertion] + shim + "\n        " + source[insertion:]
    path.write_text(source, encoding="utf-8")

print("Fixed 60 FPS requestAnimationFrame pacing applied to both NWCompat entry points.")
