#!/usr/bin/env python3
"""Parse `./gradlew :app:dependencies --configuration releaseRuntimeClasspath` and query OSV.dev."""
import json
import re
import subprocess
import sys
import urllib.request

DEP_RE = re.compile(
    r"[+\\]---\s+([A-Za-z0-9_.\-]+):([A-Za-z0-9_.\-]+):([A-Za-z0-9_.\-+]+)(?:\s+->\s+([A-Za-z0-9_.\-+]+))?"
)


def resolve_coords(gradle_output: str) -> list[tuple[str, str]]:
    coords = set()
    for line in gradle_output.splitlines():
        if "project " in line:
            continue
        m = DEP_RE.search(line)
        if not m:
            continue
        g, a, v1, v2 = m.groups()
        v = v2 or v1
        if v == "FAILED":
            continue
        coords.add((f"{g}:{a}", v))
    return sorted(coords)


def query_osv(coords: list[tuple[str, str]]) -> list[tuple[str, str, list[str]]]:
    vulns_found = []
    for i in range(0, len(coords), 100):
        chunk = coords[i : i + 100]
        payload = {
            "queries": [
                {"package": {"ecosystem": "Maven", "name": name}, "version": ver}
                for name, ver in chunk
            ]
        }
        req = urllib.request.Request(
            "https://api.osv.dev/v1/querybatch",
            data=json.dumps(payload).encode(),
            headers={"Content-Type": "application/json"},
        )
        with urllib.request.urlopen(req, timeout=30) as resp:
            data = json.loads(resp.read().decode())
        for (name, ver), res in zip(chunk, data.get("results", [])):
            vs = res.get("vulns", [])
            if vs:
                vulns_found.append((name, ver, [v["id"] for v in vs]))
    return vulns_found


def main() -> int:
    if len(sys.argv) > 1:
        text = open(sys.argv[1], encoding="utf-8").read()
    else:
        proc = subprocess.run(
            ["./gradlew", "--no-daemon", "-q", ":app:dependencies", "--configuration", "releaseRuntimeClasspath"],
            capture_output=True,
            text=True,
            check=True,
        )
        text = proc.stdout

    coords = resolve_coords(text)
    print(f"Resolved {len(coords)} unique production Maven artifacts (releaseRuntimeClasspath).")
    vulns = query_osv(coords)
    if vulns:
        print(f"FOUND {len(vulns)} vulnerable artifact(s):")
        for name, ver, ids in vulns:
            print(f"  - {name}:{ver}: {', '.join(ids)}")
        return 1
    print("0 vulnerabilities reported by OSV.dev.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
