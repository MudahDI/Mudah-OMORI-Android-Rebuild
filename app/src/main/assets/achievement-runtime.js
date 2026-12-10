/* OMORI Android achievement runtime instrumentation.
 * Hooks RPG Maker MV state transitions. Achievement rules are added only after the encrypted
 * OMORI database has been decoded and each condition has been verified.
 */
(function () {
    "use strict";
    if (window.__omoriAchievementRuntimeInstalled) return;
    window.__omoriAchievementRuntimeInstalled = true;

    var bridge = window.omoriAchievements;
    if (!bridge) return;

    function emit(type, data) {
        try { bridge.onEngineEvent(type, JSON.stringify(data || {})); } catch (_) {}
    }
    function patch(proto, method, factory, marker) {
        if (!proto || typeof proto[method] !== "function" || proto[marker]) return false;
        proto[method] = factory(proto[method]);
        proto[marker] = true;
        return true;
    }
    function install() {
        if (window.Game_Switches) {
            patch(Game_Switches.prototype, "setValue", function (original) {
                return function (id, value) {
                    var before = this.value(id);
                    var result = original.apply(this, arguments);
                    if (before !== this.value(id)) emit("switch", { id: id, value: this.value(id) });
                    return result;
                };
            }, "__omoriAchievementSwitchHook");
        }
        if (window.Game_Variables) {
            patch(Game_Variables.prototype, "setValue", function (original) {
                return function (id, value) {
                    var before = this.value(id);
                    var result = original.apply(this, arguments);
                    if (before !== this.value(id)) emit("variable", { id: id, value: this.value(id) });
                    return result;
                };
            }, "__omoriAchievementVariableHook");
        }
        if (window.Game_Map) {
            patch(Game_Map.prototype, "setup", function (original) {
                return function (mapId) {
                    var result = original.apply(this, arguments);
                    emit("map", { id: mapId });
                    return result;
                };
            }, "__omoriAchievementMapHook");
        }
        if (window.BattleManager && !BattleManager.__omoriAchievementBattleHook &&
                typeof BattleManager.endBattle === "function") {
            var endBattle = BattleManager.endBattle;
            BattleManager.endBattle = function (result) {
                emit("battle_end", {
                    result: result,
                    troopId: window.$gameTroop && $gameTroop._troopId,
                    mapId: window.$gameMap && $gameMap.mapId()
                });
                return endBattle.apply(this, arguments);
            };
            BattleManager.__omoriAchievementBattleHook = true;
        }
        if (window.Game_Party) {
            patch(Game_Party.prototype, "gainItem", function (original) {
                return function (item, amount, includeEquip) {
                    var result = original.apply(this, arguments);
                    if (item) emit("item", {
                        id: item.id, name: item.name, amount: amount,
                        count: this.numItems(item),
                        kind: item.itypeId ? "item" : (item.wtypeId ? "weapon" : (item.atypeId ? "armor" : "unknown"))
                    });
                    return result;
                };
            }, "__omoriAchievementItemHook");
        }
        if (window.Game_Actor) {
            patch(Game_Actor.prototype, "changeExp", function (original) {
                return function (exp, show) {
                    var oldLevel = this.level;
                    var result = original.apply(this, arguments);
                    if (oldLevel !== this.level) emit("actor_level", {
                        actorId: this.actorId(), from: oldLevel, to: this.level
                    });
                    return result;
                };
            }, "__omoriAchievementLevelHook");
        }
    }

    var attempts = 0;
    var timer = window.setInterval(function () {
        install();
        if (++attempts >= 120) window.clearInterval(timer);
    }, 250);
    install();
})();
