from html.parser import HTMLParser
from pathlib import Path
import os
import subprocess
import tempfile

class ScriptCollector(HTMLParser):
    def __init__(self):
        super().__init__()
        self.active = False
        self.parts = []
        self.scripts = []

    def handle_starttag(self, tag, attrs):
        if tag.lower() == "script":
            self.active = True
            self.parts = []

    def handle_data(self, data):
        if self.active:
            self.parts.append(data)

    def handle_endtag(self, tag):
        if tag.lower() == "script" and self.active:
            self.scripts.append("".join(self.parts))
            self.active = False

collector = ScriptCollector()
collector.feed(Path("web/index.html").read_text(encoding="utf-8"))
checked = 0
for index, code in enumerate(collector.scripts):
    if not code.strip():
        continue
    with tempfile.NamedTemporaryFile("w", suffix=".js", delete=False, encoding="utf-8") as handle:
        handle.write(code)
        filename = handle.name
    try:
        result = subprocess.run(["node", "--check", filename], capture_output=True, text=True)
        if result.returncode:
            print(result.stderr)
            raise SystemExit(f"Inline JavaScript block {index} failed syntax validation")
    finally:
        os.unlink(filename)
    checked += 1
print(f"Inline JavaScript syntax PASS: {checked} block(s)")
