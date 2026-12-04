"""Fail closed for known vulnerabilities in resolved Maven runtime components."""
import json
import sys
import urllib.request
from pathlib import Path

coordinates = sorted(set(Path(sys.argv[1]).read_text().splitlines()))
if not coordinates:
    raise SystemExit("No runtime dependencies resolved")
queries = []
for coordinate in coordinates:
    group, artifact, version = coordinate.split(":", 2)
    queries.append({"package": {"ecosystem": "Maven", "name": group + ":" + artifact}, "version": version})
found = []
for start in range(0, len(queries), 100):
    chunk = queries[start:start+100]
    request = urllib.request.Request("https://api.osv.dev/v1/querybatch",
        data=json.dumps({"queries": chunk}).encode(), headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(request, timeout=60) as response:
        results = json.load(response)["results"]
    if len(results) != len(chunk):
        raise SystemExit("Incomplete vulnerability response")
    for coordinate, result in zip(coordinates[start:start+100], results):
        for vulnerability in result.get("vulns", []):
            found.append((coordinate, vulnerability["id"]))
for coordinate, advisory in found:
    print(coordinate, advisory)
print(f"Checked {len(coordinates)} runtime components; {len(found)} advisory matches.")
if found:
    raise SystemExit("Resolve or review advisories before release")
