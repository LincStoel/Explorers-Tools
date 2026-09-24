"""Gathers every run-test/results/<phase>/checks.json into report.json and report.md.

    python tools/testkit/collect.py
"""
import json

from harness import RESULTS


def main():
    phases = {}
    for path in sorted(RESULTS.glob("*/checks.json")):
        phases[path.parent.name] = json.loads(path.read_text(encoding="utf-8"))
    (RESULTS / "report.json").write_text(json.dumps(phases, indent=1), encoding="utf-8")
    lines = ["# Explorer's Tools in-game checks", "", "| Phase | Passed | Failed |", "|---|---|---|"]
    failures = []
    for phase, checks in phases.items():
        failed = [c for c in checks if not c["ok"]]
        lines.append(f"| {phase} | {len(checks) - len(failed)} | {len(failed)} |")
        failures += [f"- **{phase}**: {c['check']} ({c['detail'][:160]})" for c in failed]
    total = sum(len(v) for v in phases.values())
    passed = sum(1 for v in phases.values() for c in v if c["ok"])
    lines += ["", f"**{passed}/{total} checks passed.**", ""]
    if failures:
        lines += ["## Failures", ""] + failures
    (RESULTS / "report.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("\n".join(lines))
    return passed == total


if __name__ == "__main__":
    main()
