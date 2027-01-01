#!/usr/bin/env python3
"""Record this run's coverage in the repository's own history file.

The coverage gate is a ratchet (Irvan, 31 December 2026): each run records what it measured,
and ci/coverage_ratchet.py fails only when a measure falls below the best this repository has
already recorded. The point written here is what the ratchet reads, so it has to be the same
measurement the gate graded - the report-level counters of the report the coverageFigure task
writes, over every class the app ships and nothing excluded, which is the scope that task
judges.

    python3 tools/coverage_point.py
    python3 tools/coverage_point.py --figure path/to/coverageFigure.xml --history other.json
    python3 tools/coverage_point.py --totals-json /tmp/totals.json

Run id and time come from GITHUB_RUN_ID and GITHUB_RUN_ATTEMPT inside Actions, and from
--run-id and --now outside it, so a local run records honestly instead of pretending to be a
workflow.
"""
import argparse
import datetime
import hashlib
import json
import os
import subprocess
import sys
import xml.etree.ElementTree as ET

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
DEFAULT_FIGURE = os.path.join(ROOT, "app", "build", "reports", "jacoco", "coverageFigure",
                              "coverageFigure.xml")
DEFAULT_HISTORY = os.path.join(ROOT, "coverage-history.json")

# The report's counter names, and the name the ratchet and the page use for the same measure.
COUNTERS = (("statements", "INSTRUCTION"), ("branches", "BRANCH"),
            ("lines", "LINE"), ("functions", "METHOD"))


def counters(path):
    """The report-level counters: {measure: (covered, missed)}."""
    root = ET.parse(path).getroot()
    got = {}
    for measure, name in COUNTERS:
        node = None
        for child in root:
            if child.tag == "counter" and child.get("type") == name:
                node = child
                break
        if node is None:
            continue
        got[measure] = (int(node.get("covered", 0)), int(node.get("missed", 0)))
    return got


def percentages(got):
    out = {}
    for measure, (covered, missed) in got.items():
        total = covered + missed
        out[measure] = round(100.0 * covered / total, 2) if total else 0.0
    return out


def measured(point):
    """What makes two points the same measurement: the commit, the tree and the figures."""
    return (point.get("commit"), point.get("tree"),
            tuple((m, point.get(m)) for m, _ in COUNTERS))


def append(doc, point):
    """(added, why not): a point is recorded once per run and once per measurement."""
    key = str(point.get("run_id"))
    for existing in doc["points"]:
        if str(existing.get("run_id")) == key:
            return False, "this run is already recorded"
    seen = measured(point)
    if seen[0] and seen[1]:
        for existing in doc["points"]:
            if measured(existing) == seen:
                return False, "this commit, tree and these figures are already recorded"
    doc["points"].append(point)
    doc["points"].sort(key=lambda p: p.get("run_at") or "")
    return True, ""


def git(*args):
    try:
        done = subprocess.run(["git"] + list(args), cwd=ROOT, capture_output=True, text=True,
                              check=True, timeout=30)
    except (OSError, subprocess.SubprocessError):
        return None
    return done.stdout.strip() or None


def source_hash(commit, paths):
    """The hash of the code this measurement covers: the tree at each measured path, combined.

    Two points are comparable for noise when they measured the same code. The whole-repo tree is
    not that: a docs commit or a record commit moves the tree without touching a line the
    coverage tool measured, and a pair like that is exactly the one a tolerance has to be read
    from (pantau, 1 January 2027). So each point carries the hash of the paths its slice actually
    measures. One path is its git tree hash; several are combined in a stable order, which is one
    implementation rather than a special case.

    Returns None when the commit or a path cannot be resolved, so a point without a source hash
    simply is not comparable and no tolerance is read from it.
    """
    if not commit or not paths:
        return None
    resolved = []
    for path in sorted(set(paths)):
        try:
            done = subprocess.run(["git", "rev-parse", "%s:%s" % (commit, path)], cwd=ROOT,
                                  capture_output=True, text=True, check=True, timeout=30)
        except (OSError, subprocess.SubprocessError):
            return None
        resolved.append((path, done.stdout.strip()))
    if len(resolved) == 1:
        return resolved[0][1]
    joined = "\n".join("%s %s" % (path, sha) for path, sha in resolved)
    return hashlib.sha256(joined.encode("utf-8")).hexdigest()


def main(argv=None):
    ap = argparse.ArgumentParser(description="record this run's coverage point")
    ap.add_argument("--figure", default=DEFAULT_FIGURE,
                    help="the report the coverageFigure task wrote")
    ap.add_argument("--history", default=DEFAULT_HISTORY)
    ap.add_argument("--totals-json", default=None,
                    help="also write the four figures here, for ci/coverage_ratchet.py")
    ap.add_argument("--run-id", default=None)
    ap.add_argument(
        "--source-path",
        action="append",
        default=[],
        help="a path whose code this measurement covers, or SLICE=PATH for one slice of a "
        "multi-slice point (repeatable); the point records the combined hash of them so two "
        "points that measured the same code can be compared",
    )
    ap.add_argument("--now", default=None)
    ap.add_argument("--commit", default=None)
    ap.add_argument("--tree", default=None)
    args = ap.parse_args(argv)

    if not os.path.exists(args.figure):
        print("coverage_point: no report at %s, so nothing was measured" % args.figure,
              file=sys.stderr)
        return 1
    got = counters(args.figure)
    if not got:
        print("coverage_point: the report carries no counter, so nothing was measured",
              file=sys.stderr)
        return 1
    figures = percentages(got)

    if args.totals_json:
        # The scope these figures were measured in. A floor recorded in one scope is not a verdict
        # computed in another, and the ratchet refuses to compare them.
        written = dict(figures)
        written["scope"] = "coverage-gate"
        with open(args.totals_json, "w", encoding="utf-8") as handle:
            json.dump(written, handle, indent=1)
            handle.write("\n")

    run_id = args.run_id or os.environ.get("GITHUB_RUN_ID") or ""
    attempt = os.environ.get("GITHUB_RUN_ATTEMPT") or ""
    now = args.now or datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
    point = {
        "run_id": run_id + ("-%s" % attempt if attempt and attempt != "1" else ""),
        "run_at": now,
        "commit": args.commit or git("rev-parse", "HEAD"),
        "tree": args.tree or git("rev-parse", "HEAD^{tree}"),
        # The scope this point was measured in: the gate's own, every class the app ships.
        # Only points carrying this marker can set a floor for the ratchet.
        "scope": "coverage-gate",
    }
    source = source_hash(point["commit"], args.source_path)
    if source:
        point["source"] = source
    point.update(figures)
    point["counts"] = {name: list(got[m]) for m, name in COUNTERS if m in got}

    try:
        with open(args.history, encoding="utf-8") as handle:
            doc = json.load(handle)
    except FileNotFoundError:
        doc = {"started": now[:10], "points": []}
    except ValueError as exc:
        print("coverage_point: %s is not readable JSON (%s)" % (args.history, exc),
              file=sys.stderr)
        return 1
    doc.setdefault("started", now[:10])
    doc.setdefault("points", [])

    # A point that names no scope or no source cannot set a floor: the ratchet skips it and says so.
    # Writing one anyway adds a line to the history that can never be compared, so the recorder
    # refuses instead of recording something the gate will have to explain away.
    missing = [name for name in ("scope", "source") if not point.get(name)]
    if missing:
        print("coverage_point: this point names no %s, so the ratchet could never compare it - "
              "nothing was recorded" % " and no ".join(missing), file=sys.stderr)
        return 2
    added, why_not = append(doc, point)
    if added:
        with open(args.history, "w", encoding="utf-8") as handle:
            json.dump(doc, handle, indent=1)
            handle.write("\n")
    print("coverage_point: " + ", ".join("%s %.2f%%" % (m, figures[m]) for m, _ in COUNTERS
                                         if m in figures)
          + " (%s)" % ("recorded" if added else "nothing to record: " + why_not))
    return 0


if __name__ == "__main__":
    sys.exit(main())
