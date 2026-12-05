"""List Kotlin string literals that need a localization triage, with source locations."""
from pathlib import Path
import re
import subprocess

root = Path(__file__).resolve().parents[1]
paths = subprocess.check_output(
    ["git", "ls-files", "app/src/main"], cwd=root, text=True
).splitlines()
literal = re.compile(r'"((?:\\.|[^"\\])*)"')
for name in paths:
    if not name.endswith(".kt"):
        continue
    for line_no, line in enumerate((root / name).read_text(encoding="utf8").splitlines(), 1):
        if line.lstrip().startswith(("//", "*", "import ")):
            continue
        for match in literal.finditer(line):
            value = match[1]
            if re.search(r"[A-Za-z]{2}", value):
                print(f"{name}:{line_no}\t{value}")
