/* Node smoke test for lab-core.js (no browser needed).
   Run: node research/synergies/prototypes/test_lab_core.js */
"use strict";
const assert = require("assert");
const path = require("path");
const fs = require("fs");
const core = require("./lab-core.js");

const proposal = JSON.parse(fs.readFileSync(path.join(__dirname, "..", "data", "synergies-v2.proposal.json"), "utf8"));
const elements = JSON.parse(fs.readFileSync(path.join(__dirname, "..", "data", "elements.json"), "utf8"));
const ruleIndex = core.buildRuleIndex(proposal.rules);
const tier2 = elements.tier2Candidates;

let nextId = 1;
function U(kind, el, c, r) { return { id: nextId++, kind, el, c, r }; }
function board(spec) { nextId = 1; return spec.map(([kind, el, c, r]) => U(kind, el, c, r)); }
function bySlime(resolved, el) { return resolved.filter(x => x.slimeEl === el); }
function activeIds(r) { return r.active.map(a => a.rule.id).join(","); }
function reasons(r) { return r.rejected.map(x => x.reason).sort().join(","); }

let passed = 0;
function test(name, fn) { fn(); passed++; console.log("PASS", name); }

test("matrix index has 36 directed cells", () => {
  assert.strictEqual(Object.keys(ruleIndex).length, 36);
});

test("preset 1: fire + water flower + electric flower -> steam + chain, tier-2 hint", () => {
  const res = core.resolveSlimes(board([
    ["slime", "fire", 3, 1], ["flower", "water", 4, 1], ["flower", "electric", 3, 2]
  ]), ruleIndex, tier2);
  const f = bySlime(res, "fire")[0];
  assert.strictEqual(activeIds(f), "fire_water_steam,fire_electric");
  assert.strictEqual(f.rejected.length, 0);
  assert.strictEqual(f.hints.map(h => h.id).join(","), "thundercloud");
});

test("preset 2: priorities 10/5/5 + cap and column tie-break", () => {
  const res = core.resolveSlimes(board([
    ["slime", "fire", 4, 0], ["flower", "electric", 3, 0], ["flower", "light", 5, 0], ["flower", "nature", 4, 1]
  ]), ruleIndex, tier2);
  const f = bySlime(res, "fire")[0];
  assert.strictEqual(activeIds(f), "fire_nature,fire_electric");
  assert.strictEqual(f.rejected.length, 1);
  assert.strictEqual(f.rejected[0].cand.rule.id, "fire_light");
  assert.strictEqual(f.rejected[0].reason, "cap");
});

test("preset 3: two equal flowers do not stack; lower column wins", () => {
  const res = core.resolveSlimes(board([
    ["slime", "fire", 3, 1], ["flower", "nature", 2, 1], ["flower", "nature", 4, 1]
  ]), ruleIndex, tier2);
  const f = bySlime(res, "fire")[0];
  assert.strictEqual(f.active.length, 1);
  assert.strictEqual(f.active[0].c, 2);
  assert.strictEqual(f.rejected[0].cand.c, 4);
  assert.strictEqual(f.rejected[0].reason, "duplicate");
});

test("preset 4: grove + vampirism (utility only), tier-2 tree_of_life hint", () => {
  const res = core.resolveSlimes(board([
    ["slime", "nature", 2, 1], ["flower", "light", 3, 1], ["flower", "water", 1, 1]
  ]), ruleIndex, tier2);
  const n = bySlime(res, "nature")[0];
  assert.strictEqual(activeIds(n), "nature_light_grove,nature_water");
  assert.strictEqual(n.hints.map(h => h.id).join(","), "tree_of_life");
});

test("preset 5: two forms on one slime -> solar_flare + plasma, tier-2 supernova hint", () => {
  const res = core.resolveSlimes(board([
    ["slime", "light", 3, 1], ["flower", "fire", 2, 1], ["flower", "electric", 4, 1]
  ]), ruleIndex, tier2);
  const l = bySlime(res, "light")[0];
  assert.strictEqual(activeIds(l), "light_fire_solar_flare,light_electric_plasma");
  assert.strictEqual(l.hints.map(h => h.id).join(","), "supernova");
});

test("preset 6: resonance is second slot after ignite", () => {
  const res = core.resolveSlimes(board([
    ["slime", "water", 2, 1], ["flower", "water", 3, 1], ["flower", "fire", 2, 2]
  ]), ruleIndex, tier2);
  const w = bySlime(res, "water")[0];
  assert.strictEqual(activeIds(w), "water_fire,water_water_resonance");
});

test("non-adjacent flower is ignored", () => {
  const res = core.resolveSlimes(board([
    ["slime", "fire", 0, 0], ["flower", "nature", 2, 0]
  ]), ruleIndex, tier2);
  assert.strictEqual(bySlime(res, "fire")[0].active.length, 0);
});

test("unit insertion order does not change resolution", () => {
  const spec = [["slime", "fire", 3, 1], ["flower", "nature", 2, 1], ["flower", "nature", 4, 1], ["flower", "water", 3, 2]];
  const a = core.resolveSlimes(board(spec), ruleIndex, tier2);
  const b = core.resolveSlimes(board(spec.slice().reverse()), ruleIndex, tier2);
  const norm = r => r.map(x => [x.slimeEl, x.c, x.r, activeIds(x), reasons(x)].join(":")).join(";");
  assert.strictEqual(norm(a), norm(b));
});

test("group conflict (chain vs explosion) is rejected when both are offered", () => {
  const synth = Object.assign({}, ruleIndex, {
    "fire_slime|water_flower": { id: "synthetic_a", slime: "fire_slime", flower: "water_flower", effectId: "chain", group: "secondary", priority: 30 },
    "fire_slime|nature_flower": { id: "synthetic_b", slime: "fire_slime", flower: "nature_flower", effectId: "explosion", group: "secondary", priority: 25 }
  });
  const res = core.resolveSlimes(board([
    ["slime", "fire", 3, 1], ["flower", "water", 4, 1], ["flower", "nature", 2, 1]
  ]), synth, tier2);
  const f = bySlime(res, "fire")[0];
  assert.strictEqual(f.active.length, 1);
  assert.strictEqual(f.active[0].rule.effectId, "chain");
  assert.strictEqual(f.rejected[0].reason, "group");
});

test("totalAddedDps sums model values for active rules", () => {
  const added = { "fire_water_steam": 24.0, "fire_electric": 24.0 };
  const res = core.resolveSlimes(board([
    ["slime", "fire", 3, 1], ["flower", "water", 4, 1], ["flower", "electric", 3, 2]
  ]), ruleIndex, tier2);
  assert.strictEqual(core.totalAddedDps(res, added), 48);
});

console.log("lab-core tests: " + passed + " passed");
