// Writes species/minigame_kinds.json: which minigames each animal can play, worked out
// by the real mgKinds() in minigames.js, for the Android Field Guide's "Minigames" line
// (the website asks mgKinds itself). Run it again when animals, habitat roles or
// minigame kinds change:   node tools/levelcheck/kinds.js
const fs = require("fs"), path = require("path");
const { G, ctx } = require("./check.js");
const ROOT = path.join(__dirname, "../..");
ctx.__idx = JSON.parse(fs.readFileSync(path.join(ROOT, "species/sprites/anim/index.json"), "utf8"));
G("habAnimIdx = globalThis.__idx;");
const species = new Map();
for (const f of fs.readdirSync(path.join(ROOT, "species")).filter((f) => /_100\.csv$/.test(f)).sort()) {
  const [head, ...rows] = fs.readFileSync(path.join(ROOT, "species", f), "utf8").trim().split(/\r?\n/);
  const cols = head.split(",");
  const iSlug = cols.indexOf("slug"), iCat = cols.indexOf("category");
  for (const r of rows) { const c = r.split(","); if (c[iSlug] && !species.has(c[iSlug])) species.set(c[iSlug], c[iCat]); }
}
ctx.__sp = [...species].sort().map(([slug, category]) => ({ slug, category }));
const kinds = G("Object.fromEntries(globalThis.__sp.map((s) => [s.slug, mgKinds(s)]).filter(([, k]) => k.length))");
const games = G("Object.fromEntries(MG_GAMES.map((g) => [g.key, g.title]))");
const out = path.join(ROOT, "species/minigame_kinds.json");
fs.writeFileSync(out, JSON.stringify({ about: "Made by tools/levelcheck/kinds.js from minigames.js; don't edit by hand.", games, kinds }) + "\n");
console.log(`${Object.keys(kinds).length} of ${species.size} animals can play -> ${out}`);
