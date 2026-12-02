// PostToolUse hook for Edit / Write / MultiEdit: run the formatter/linter for the edited file type,
// only if the tool is installed. Formatting is silent; remaining lint errors are fed back to Claude
// (exit 2 + stderr). Never fails because a tool is missing.
import { spawnSync } from "node:child_process";
import { existsSync } from "node:fs";
import path from "node:path";
import { readInput, relPath, projectDir } from "./lib.mjs";

const input = await readInput();
const file = input.tool_input?.file_path;
const rel = relPath(input, file);
if (!rel || /(^|\/)(node_modules|build|release|video)\//.test(rel)) process.exit(0);

const root = projectDir(input);
const abs = path.join(root, rel);
const win = process.platform === "win32";
const problems = [];

function run(cmd, args, cwd) {
  // Windows needs shell: true for .cmd shims, so paths with spaces must be quoted by hand.
  const q = (s) => (win && /\s/.test(s) ? `"${s}"` : s);
  const r = spawnSync(q(cmd), args.map(q), { cwd, encoding: "utf8", shell: win, timeout: 60_000 });
  return { ok: r.status === 0, out: `${r.stdout || ""}${r.stderr || ""}`.trim(), missing: r.error?.code === "ENOENT" };
}

function localBin(dir, name) {
  const p = path.join(dir, "node_modules", ".bin", win ? `${name}.cmd` : name);
  return existsSync(p) ? p : null;
}

function onPath(name) {
  const r = spawnSync(win ? "where" : "which", [name], { encoding: "utf8" });
  return r.status === 0;
}

const ext = path.extname(rel).toLowerCase();
const PRETTIER_EXT = [".ts", ".tsx", ".js", ".jsx", ".mjs", ".cjs", ".json", ".css", ".md", ".yml", ".yaml", ".html"];

// Prettier: repo-wide config (.prettierrc.json, .prettierignore), root install (`npm ci`).
// Java under app/ and tests/ has no formatter; follow the style of the file you edit.
if (PRETTIER_EXT.includes(ext)) {
  const prettier = localBin(root, "prettier");
  if (prettier) {
    const r = run(prettier, ["--write", "--ignore-unknown", abs], root);
    if (!r.ok && r.out)
      problems.push(`Prettier (${rel}):
${r.out}`);
  }
}

if (ext === ".sh" && onPath("shellcheck")) {
  const r = run("shellcheck", [abs], root);
  if (!r.ok && r.out) problems.push(`shellcheck (${rel}):\n${r.out}`);
}

if (problems.length) {
  process.stderr.write(
    `Lint problems remain after auto-fix – please fix them:\n\n${problems.join("\n\n").slice(0, 6000)}\n`,
  );
  process.exit(2);
}
process.exit(0);
