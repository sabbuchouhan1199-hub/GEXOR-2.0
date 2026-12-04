"""Check tracked source for common secret patterns and accidental binary credentials."""
import re
import subprocess
from pathlib import Path

version = Path("VERSION").read_text().strip()
if not re.fullmatch(r"1\.(?:[0-9]|10)\.(?:[0-9]|10)", version):
    raise SystemExit("VERSION must be an approved V1 version")
patterns = {
    "GitHub credential": rb"\b(?:gh[pousr]_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{40,})\b",
    "Google API key": rb"\bAIza[0-9A-Za-z_-]{35}\b",
    "Private key": rb"-----BEGIN (?:RSA |EC |OPENSSH |ENCRYPTED )?PRIVATE KEY-----",
    "OpenAI credential": rb"\bsk-(?:proj-)?[A-Za-z0-9_-]{35,}\b",
    "AWS access ID": rb"\bAKIA[A-Z0-9]{16}\b",
}
blocked = {".jks", ".keystore", ".p12", ".pfx", ".key", ".pem", ".apk"}
issues = []
files = subprocess.check_output(["git", "ls-files", "-z"]).decode().split("\0")
for name in filter(None, files):
    path = Path(name)
    if path.suffix.lower() in blocked or path.name == ".env" or (path.name.startswith(".env.") and path.name != ".env.example"):
        issues.append((name, "restricted file"))
        continue
    if name == ".github/scripts/check-source.py":
        continue
    data = path.read_bytes()
    for label, pattern in patterns.items():
        if re.search(pattern, data):
            issues.append((name, label))
for name, label in issues:
    print(f"{name}: {label} (value withheld)")
if issues:
    raise SystemExit("Source hygiene check failed")
print(f"Source hygiene passed; V1 version {version}.")
