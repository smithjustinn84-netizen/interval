#!/usr/bin/env python3
"""Fails unless every job of a CI run passed: the `CI` job, the one check `main` requires.

The workflow's `needs.*.result` is not enough by itself. When GitHub finds no macOS runner for a job it cancels
it, and `needs` then says none of `cancelled`, `failure` and `skipped` for it, so a run whose iOS jobs never ran passed
(run 51151900901, 2026-12-22). So the jobs' own conclusions are read from GitHub's API, and each has to be `success`:
anything else, a value not known here included, fails.

Usage: `python3 tools/ci_gate.py <run id>`, with `gh` signed in (GH_TOKEN, and GH_REPO outside a checkout), on any
finished run. In the workflow NEEDS is `toJSON(needs)`, held to the same rule. `--self-test` checks the rules.
Standard library only.
"""

import json
import os
import subprocess
import sys
import time

GATE = "CI"
# Runs beside the gate on a version tag, and is skipped otherwise.
NOT_GATED = {GATE, "signed bundle (android)"}
# What a full or a quick run always holds, by the start of its name: a list without one is not the whole run.
EXPECTED = ["versions, lint, detekt", "build, test (linux)", "plan (ios tests)", "build (ios)", "test (ios "]
# The API can be a moment behind the job that just finished.
TRIES = 6
WAIT_SECONDS = 5


def unsettled(jobs: list[dict]) -> bool:
    return any(job["status"] != "completed" for job in jobs if job["name"] not in NOT_GATED)


def problems(jobs: list[dict], needs: dict) -> list[str]:
    gated = [job for job in jobs if job["name"] not in NOT_GATED]
    found = [
        f"{job['name']}: {job['conclusion'] or job['status']}" for job in gated if job["conclusion"] != "success"
    ]
    found += [f"{name}: not in the run" for name in EXPECTED if not any(j["name"].startswith(name) for j in gated)]
    found += [f"needs.{name}: {need['result']!r}" for name, need in needs.items() if need["result"] != "success"]
    return found


def fetch(run_id: str) -> list[dict]:
    # The latest attempt of each job, so a rerun of the failed ones counts with those that passed before.
    path = f"repos/{{owner}}/{{repo}}/actions/runs/{run_id}/jobs?filter=latest&per_page=100"
    out = subprocess.run(["gh", "api", path], check=True, capture_output=True, text=True).stdout
    return json.loads(out)["jobs"]


def self_test() -> None:
    def run(changes: dict | None = None, without: str | None = None) -> list[dict]:
        results = {name: "success" for name in EXPECTED[:-1]} | {"test (ios 1)": "success", "test (ios 2)": "success"}
        results |= {GATE: None, "signed bundle (android)": "skipped"} | (changes or {})
        return [
            {"name": name, "status": "completed" if result else "in_progress", "conclusion": result}
            for name, result in results.items()
            if name != without
        ]

    passed = {"ios": {"result": "success"}}
    cases = [
        ("every job passed", run(), passed, True),
        ("the release still running", run({"signed bundle (android)": None}), passed, True),
        ("no runner for one shard", run({"test (ios 2)": "cancelled"}), passed, False),
        ("no runner for the iOS build", run({"build (ios)": "cancelled"}), passed, False),
        ("a failed job", run({"build, test (linux)": "failure"}), passed, False),
        ("a skipped job", run({"build (ios)": "skipped"}), passed, False),
        ("a job timed out", run({"build (ios)": "timed_out"}), passed, False),
        ("a job not finished", run({"build (ios)": None}), passed, False),
        ("a job missing", run(without="build (ios)"), passed, False),
        ("no jobs", [], {}, False),
        ("needs with a value unknown here", run(), {"ios": {"result": "abandoned"}}, False),
        ("needs with nothing", run(), {"ios": {"result": ""}}, False),
    ]
    for name, jobs, needs, expected in cases:
        found = problems(jobs, needs)
        assert (not found) == expected, f"{name}: {found}"
    print(f"{len(cases)} cases pass")


def main() -> None:
    args = sys.argv[1:]
    if args == ["--self-test"]:
        self_test()
        return
    if len(args) != 1:
        sys.exit("usage: ci_gate.py <run id>  (or --self-test)")
    needs = json.loads(os.environ.get("NEEDS") or "{}")
    # Printed, so that the log says what `needs` holds for a job no runner took.
    print("needs:", {name: need["result"] for name, need in needs.items()})
    jobs = fetch(args[0])
    for _ in range(TRIES - 1):
        if not unsettled(jobs):
            break
        time.sleep(WAIT_SECONDS)
        jobs = fetch(args[0])
    found = problems(jobs, needs)
    if found:
        sys.exit("Not every job passed:\n  " + "\n  ".join(found))
    print("Every job passed")


if __name__ == "__main__":
    main()
