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
                var troop = window.$gameTroop;
                emit("battle_end", {
                    result: result,
                    troopId: troop && troop._troopId,
                    mapId: window.$gameMap && $gameMap.mapId()
                });
                // RPG Maker result 0 is victory. Count enemies only after a confirmed win.
                if (result === 0 && troop && typeof troop.members === "function") {
                    troop.members().forEach(function (enemy) {
                        if (enemy && typeof enemy.name === "function") {
                            emit("enemy_defeated", { name: enemy.name(), troopId: troop._troopId });
                        }
                    });
                }
                return endBattle.apply(this, arguments);
            };
            BattleManager.__omoriAchievementBattleHook = true;

            if (typeof BattleManager.startAction === "function" && !BattleManager.__omoriAchievementSkillHook) {
                var startAction = BattleManager.startAction;
                BattleManager.startAction = function () {
                    var subject = this._subject;
                    var action = subject && typeof subject.currentAction === "function" ? subject.currentAction() : null;
                    var item = action && typeof action.item === "function" ? action.item() : null;
                    if (item && item.name) emit("skill_use", { name: item.name });
                    return startAction.apply(this, arguments);
                };
                BattleManager.__omoriAchievementSkillHook = true;
            }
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
            patch(Game_Actor.prototype, "setName", function (original) {
                return function (name) {
                    var result = original.apply(this, arguments);
                    emit("actor_name", {
                        actorId: typeof this.actorId === "function" ? this.actorId() : this._actorId,
                        name: name
                    });
                    return result;
                };
            }, "__omoriAchievementNameHook");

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

    // Some OMORI name-entry paths do not call the public setName hook consistently.
    // Poll the authoritative player actor name so the tested Easter egg is still reported.
    var cleverReported = false;
    window.setInterval(function () {
        if (cleverReported || !window.$gameActors ||
                typeof window.$gameActors.actor !== "function") return;
        try {
            var player = window.$gameActors.actor(1);
            if (!player) return;
            var playerName = typeof player.name === "function" ? player.name() : player._name;
            if (String(playerName || "").trim().toUpperCase() === "OMOCAT") {
                cleverReported = true;
                emit("actor_name", { actorId: 1, name: "OMOCAT", source: "player_actor_poll" });
            }
        } catch (_) {}
    }, 300);
})();
