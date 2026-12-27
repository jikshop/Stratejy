/* Read-only legacy storage audit. Never writes, normalizes, or deletes data. */
(function () {
  "use strict";
  const KEYS = Object.freeze([
    "strategy_notebook_v1",
    "rahbord_theme_v1",
    "rahbord_overlay_enabled"
  ]);
  const STEP_STATES = new Set(["current", "pending", "done", "failed", "review"]);
  const RUN_STATUSES = new Set(["active", "completed"]);

  function parse(raw) {
    try { return { ok: true, value: JSON.parse(raw) }; }
    catch (_) { return { ok: false, error: "INVALID_JSON" }; }
  }
  function isObject(value) {
    return value !== null && typeof value === "object" && !Array.isArray(value);
  }
  function auditStrategyData(value) {
    const issues = [];
    if (!isObject(value)) return { valid: false, issues: ["ROOT_NOT_OBJECT"] };
    if (!Array.isArray(value.strategies)) issues.push("STRATEGIES_NOT_ARRAY");
    if (!Array.isArray(value.runs)) issues.push("RUNS_NOT_ARRAY");
    const strategies = Array.isArray(value.strategies) ? value.strategies : [];
    const runs = Array.isArray(value.runs) ? value.runs : [];
    strategies.forEach((s, i) => {
      if (!isObject(s)) { issues.push(`STRATEGY_${i}_NOT_OBJECT`); return; }
      if (typeof s.id !== "string" || !s.id) issues.push(`STRATEGY_${i}_ID_INVALID`);
      if (typeof s.name !== "string") issues.push(`STRATEGY_${i}_NAME_INVALID`);
      if (!Array.isArray(s.steps)) issues.push(`STRATEGY_${i}_STEPS_INVALID`);
      else s.steps.forEach((step, j) => {
        if (!Array.isArray(step) || step.length !== 3 || !step.every(x => typeof x === "string")) {
          issues.push(`STRATEGY_${i}_STEP_${j}_INVALID`);
        }
      });
    });
    let activeRuns = 0, completedRuns = 0;
    runs.forEach((r, i) => {
      if (!isObject(r)) { issues.push(`RUN_${i}_NOT_OBJECT`); return; }
      if (typeof r.id !== "string" || !r.id) issues.push(`RUN_${i}_ID_INVALID`);
      if (!RUN_STATUSES.has(r.status)) issues.push(`RUN_${i}_STATUS_INVALID`);
      if (r.status === "active") activeRuns++;
      if (r.status === "completed") completedRuns++;
      if (!Array.isArray(r.states)) issues.push(`RUN_${i}_STATES_INVALID`);
      else r.states.forEach((state, j) => {
        if (!STEP_STATES.has(state)) issues.push(`RUN_${i}_STATE_${j}_INVALID`);
      });
      if (!Number.isInteger(r.current) || r.current < 0) issues.push(`RUN_${i}_CURRENT_INVALID`);
      if (!isObject(r.stepNotes)) issues.push(`RUN_${i}_STEPNOTES_INVALID`);
      if (!Array.isArray(r.history)) issues.push(`RUN_${i}_HISTORY_INVALID`);
      // strategySnapshot is deliberately not required: older records may rely on strategyId.
    });
    return {
      valid: issues.length === 0,
      strategies: strategies.length,
      runs: runs.length,
      activeRuns,
      completedRuns,
      issues
    };
  }
  function audit() {
    const report = {
      origin: location.origin,
      timestamp: new Date().toISOString(),
      readOnly: true,
      entries: {}
    };
    for (const key of KEYS) {
      const raw = localStorage.getItem(key);
      if (raw === null) { report.entries[key] = { exists: false }; continue; }
      if (key === "rahbord_overlay_enabled") {
        report.entries[key] = { exists: true, valid: raw === "1", enabled: raw === "1" };
        continue;
      }
      const parsed = parse(raw);
      if (!parsed.ok) {
        report.entries[key] = { exists: true, valid: false, error: parsed.error };
        continue;
      }
      if (key === "strategy_notebook_v1") {
        report.entries[key] = { exists: true, ...auditStrategyData(parsed.value) };
      } else {
        const v = parsed.value;
        const valid = isObject(v) &&
          (v.level === undefined || typeof v.level === "string") &&
          (v.mode === undefined || typeof v.mode === "string") &&
          (v.accent === undefined || typeof v.accent === "string") &&
          (v.density === undefined || typeof v.density === "string");
        report.entries[key] = {
          exists: true, valid,
          fields: isObject(v) ? Object.keys(v) : [],
          issues: valid ? [] : ["THEME_SCHEMA_INVALID"]
        };
      }
    }
    return report;
  }
  window.RahbordMigrationAudit = Object.freeze({ audit });
})();
