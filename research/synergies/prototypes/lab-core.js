/* Pure resolver for the ELEMENTAL LAB prototype (research artifact, D-level hypothesis).
   Mirrors the proposed v2 rule: per slime, take up to two neighbour flowers ordered by
   priority DESC -> distance^2 ASC -> flower row ASC -> flower col ASC -> ruleId ASC;
   skip duplicate effects and already-used effect groups. No DOM, no side effects. */
(function (root, factory) {
  var api = factory();
  if (typeof module === "object" && module.exports) module.exports = api;
  else root.LabCore = api;
})(typeof globalThis !== "undefined" ? globalThis : this, function () {
  "use strict";

  function buildRuleIndex(rules) {
    var idx = {};
    for (var i = 0; i < rules.length; i++) {
      var r = rules[i];
      idx[r.slime + "|" + r.flower] = r;
    }
    return idx;
  }

  function compareCandidates(a, b) {
    if (b.rule.priority !== a.rule.priority) return b.rule.priority - a.rule.priority;
    if (a.dist2 !== b.dist2) return a.dist2 - b.dist2;
    if (a.r !== b.r) return a.r - b.r;
    if (a.c !== b.c) return a.c - b.c;
    if (a.rule.id < b.rule.id) return -1;
    if (a.rule.id > b.rule.id) return 1;
    return 0;
  }

  function isAdjacent(a, b) {
    var dx = Math.abs(a.c - b.c);
    var dy = Math.abs(a.r - b.r);
    return Math.max(dx, dy) === 1;
  }

  function resolveSlimes(units, ruleIndex, tier2Candidates) {
    var slimes = units.filter(function (u) { return u.kind === "slime"; });
    var flowers = units.filter(function (u) { return u.kind === "flower"; });
    var out = [];
    for (var i = 0; i < slimes.length; i++) {
      var s = slimes[i];
      var candidates = [];
      for (var j = 0; j < flowers.length; j++) {
        var f = flowers[j];
        if (!isAdjacent(s, f)) continue;
        var rule = ruleIndex[s.el + "_slime|" + f.el + "_flower"];
        if (!rule) continue;
        candidates.push({
          flowerId: f.id, flowerEl: f.el, c: f.c, r: f.r,
          dist2: (f.c - s.c) * (f.c - s.c) + (f.r - s.r) * (f.r - s.r),
          rule: rule
        });
      }
      candidates.sort(compareCandidates);
      var active = [], rejected = [];
      var usedEffects = {}, usedGroups = {};
      for (var k = 0; k < candidates.length; k++) {
        var cand = candidates[k];
        if (active.length >= 2) {
          rejected.push({ cand: cand, reason: "cap" });
        } else if (usedEffects[cand.rule.effectId]) {
          rejected.push({ cand: cand, reason: "duplicate" });
        } else if (usedGroups[cand.rule.group]) {
          rejected.push({ cand: cand, reason: "group" });
        } else {
          active.push(cand);
          usedEffects[cand.rule.effectId] = true;
          usedGroups[cand.rule.group] = true;
        }
      }
      var hints = [];
      if (active.length === 2 && tier2Candidates && tier2Candidates.length) {
        var activeIds = active.map(function (a) { return a.rule.id; }).sort().join("|");
        for (var t = 0; t < tier2Candidates.length; t++) {
          var t2 = tier2Candidates[t];
          if (t2.slime !== s.el) continue;
          var parents = (t2.parents || []).slice().sort().join("|");
          if (parents === activeIds) hints.push(t2);
        }
      }
      out.push({
        slimeId: s.id, slimeEl: s.el, c: s.c, r: s.r,
        active: active, rejected: rejected, hints: hints
      });
    }
    out.sort(function (a, b) {
      return (a.r - b.r) || (a.c - b.c) || (a.slimeId - b.slimeId);
    });
    return out;
  }

  function totalAddedDps(resolved, addedByRuleId) {
    var total = 0;
    for (var i = 0; i < resolved.length; i++) {
      for (var j = 0; j < resolved[i].active.length; j++) {
        var ruleId = resolved[i].active[j].rule.id;
        if (Object.prototype.hasOwnProperty.call(addedByRuleId, ruleId)) {
          total += addedByRuleId[ruleId];
        }
      }
    }
    return Math.round(total * 1000) / 1000;
  }

  return {
    buildRuleIndex: buildRuleIndex,
    compareCandidates: compareCandidates,
    isAdjacent: isAdjacent,
    resolveSlimes: resolveSlimes,
    totalAddedDps: totalAddedDps
  };
});
