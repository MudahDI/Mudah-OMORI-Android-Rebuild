/* Runtime compatibility layer informed by FifoMori's OMORI-specific fixes.
 * Repairs RPG Maker MV window-part construction and restores a predictable scene loop.
 * This is deliberately isolated from game data and mod files.
 */
(function () {
    "use strict";
    if (window.__omoriRenderCompatBootstrapped) return;
    window.__omoriRenderCompatBootstrapped = true;

    var attempts = 0;
    function install() {
        var W = window.Window;
        var SM = window.SceneManager;
        var G = window.Graphics;
        var P = window.PIXI;

        if (!W || !W.prototype || !SM || !G || !P ||
            !window.Sprite || !window.TilingSprite) {
            if (++attempts < 40) window.setTimeout(install, 100);
            return;
        }
        if (window.__omoriRenderCompatInstalled) return;
        window.__omoriRenderCompatInstalled = true;

        // RPG Maker MV's custom window-part setup is fragile on the WebView renderer.
        // Build the standard independent layers explicitly so frame, contents, cursor,
        // arrows and pause marker are all attached to the display tree.
        W.prototype._createAllParts = function () {
            this._windowSpriteContainer = new P.Container();
            this._windowContentsSprite = new Sprite();
            this._downArrowSprite = new Sprite();
            this._upArrowSprite = new Sprite();
            this._windowPauseSignSprite = new Sprite();
            this.addChild(this._windowSpriteContainer);
            this.addChild(this._windowContentsSprite);
            this.addChild(this._downArrowSprite);
            this.addChild(this._upArrowSprite);
            this.addChild(this._windowPauseSignSprite);

            this._windowBackSprite = new Sprite();
            this._windowBackSprite.addChild(new TilingSprite());
            this._windowSpriteContainer.addChild(this._windowBackSprite);

            this._windowFrameSprite = new Sprite();
            for (var i = 0; i < 8; i++) this._windowFrameSprite.addChild(new Sprite());
            this._windowSpriteContainer.addChild(this._windowFrameSprite);

            this._windowCursorSprite = new Sprite();
            for (var j = 0; j < 9; j++) this._windowCursorSprite.addChild(new Sprite());
            this.addChild(this._windowCursorSprite);
        };

        W.prototype._setRectPartsGeometry = function (sprite, source, dest, margin) {
            var children = sprite.children;
            var sourceMidW = source.width - margin * 2;
            var sourceMidH = source.height - margin * 2;
            var destMidW = dest.width - margin * 2;
            var destMidH = dest.height - margin * 2;
            sprite.setFrame(0, 0, dest.width, dest.height);
            sprite.move(dest.x, dest.y);
            var positions = [
                [0, 0], [dest.width - margin, 0],
                [0, dest.height - margin], [dest.width - margin, dest.height - margin],
                [margin, 0], [margin, dest.height - margin],
                [0, margin], [dest.width - margin, margin]
            ];
            var frames = [
                [source.x, source.y, margin, margin],
                [source.x + source.width - margin, source.y, margin, margin],
                [source.x, source.y + source.height - margin, margin, margin],
                [source.x + source.width - margin, source.y + source.height - margin, margin, margin],
                [source.x + margin, source.y, sourceMidW, margin],
                [source.x + margin, source.y + source.height - margin, sourceMidW, margin],
                [source.x, source.y + margin, margin, sourceMidH],
                [source.x + source.width - margin, source.y + margin, margin, sourceMidH]
            ];
            for (var k = 0; k < 8; k++) {
                children[k].setFrame.apply(children[k], frames[k]);
                children[k].move(positions[k][0], positions[k][1]);
            }
            children[4].scale.x = destMidW / sourceMidW;
            children[5].scale.x = destMidW / sourceMidW;
            children[6].scale.y = destMidH / sourceMidH;
            children[7].scale.y = destMidH / sourceMidH;
            if (children[8]) {
                children[8].setFrame(source.x + margin, source.y + margin, sourceMidW, sourceMidH);
                children[8].move(margin, margin);
                children[8].scale.x = destMidW / sourceMidW;
                children[8].scale.y = destMidH / sourceMidH;
            }
            for (var n = 0; n < children.length; n++) {
                children[n].visible = dest.width > 0 && dest.height > 0;
            }
        };

        W.prototype._refreshBack = function () {
            var margin = this._margin;
            var width = Math.max(0, this._width - margin * 2);
            var height = Math.max(0, this._height - margin * 2);
            var back = this._windowBackSprite;
            var tile = back.children[0];
            back.bitmap = this._windowskin;
            back.setFrame(0, 0, 95, 95);
            back.move(margin, margin);
            back.scale.x = width / 95;
            back.scale.y = height / 95;
            tile.bitmap = this._windowskin;
            tile.setFrame(0, 96, 96, 96);
            tile.move(0, 0, width, height);
            tile.scale.x = 1 / back.scale.x;
            tile.scale.y = 1 / back.scale.y;
            back.setColorTone(this._colorTone);
        };

        W.prototype._refreshFrame = function () {
            var rect = { x: 0, y: 0, width: this._width, height: this._height };
            var skin = { x: 96, y: 0, width: 96, height: 96 };
            for (var i = 0; i < this._windowFrameSprite.children.length; i++) {
                this._windowFrameSprite.children[i].bitmap = this._windowskin;
            }
            this._setRectPartsGeometry(this._windowFrameSprite, skin, rect, 24);
        };

        W.prototype._refreshCursor = function () {
            var rect = this._cursorRect.clone();
            var skin = { x: 96, y: 96, width: 48, height: 48 };
            for (var i = 0; i < this._windowCursorSprite.children.length; i++) {
                this._windowCursorSprite.children[i].bitmap = this._windowskin;
            }
            this._setRectPartsGeometry(this._windowCursorSprite, skin, rect, 4);
        };

        // Restore the engine's full update sequence; the FifoMori comparison shows
        // OMORI's patched loop can otherwise skip frame bookkeeping and scene updates.
        if (typeof G.tickStart === "function" && typeof G.tickEnd === "function" &&
            typeof SM.updateInputData === "function" && typeof SM.updateManagers === "function" &&
            typeof SM.updateMain === "function" && typeof SM.catchException === "function") {
            SM.update = function () {
                try {
                    G.tickStart();
                    this.updateInputData();
                    this.updateManagers();
                    this.updateMain();
                    G.tickEnd();
                } catch (error) {
                    this.catchException(error);
                }
            };
            SM.updateMain = function () {
                this.changeScene();
                this.updateScene();
                this.renderScene();
                this.requestUpdate();
            };
            SM.requestUpdate = function () {
                if (!this._stopped) window.requestAnimationFrame(this.update.bind(this));
            };
            SM.stop = function () { this._stopped = true; };
            SM.isFocus = function () { return true; };
        }

        if (P.Ticker && P.Ticker.shared) SM.ticker = P.Ticker.shared;

        // Guard the battle stress-bar filter update against a missing filter array.
        if (window.Scene_Battle && Scene_Battle.prototype &&
            typeof Scene_Battle.prototype.updateMainToneFilter === "function") {
            var originalToneUpdate = Scene_Battle.prototype.updateMainToneFilter;
            Scene_Battle.prototype.updateMainToneFilter = function () {
                if (this._stressBar && !this._stressBar.filters) this._stressBar.filters = [];
                return originalToneUpdate.apply(this, arguments);
            };
        }

        try { console.info("[OMORI Android] FifoMori-compatible window/scene fixes installed"); }
        catch (_) {}
    }

    install();
})();
