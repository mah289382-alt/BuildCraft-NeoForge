import os
import re

ROOT = os.path.join("src", "main", "java", "buildcraft")

OFFSET_RE = re.compile(r"\.offset\(([a-zA-Z_][a-zA-Z0-9_]*)\)")

# patterns that indicate IDENT is declared as Direction
def is_direction_var(content, ident):
    patterns = [
        rf"\bDirection\s+{ident}\b",
        rf"\bDirection\.Axis\s+{ident}\b",
    ]
    for p in patterns:
        if re.search(p, content):
            return True
    return False

changed_files = 0
total = 0

for dirpath, dirnames, filenames in os.walk(ROOT):
    for fn in filenames:
        if not fn.endswith(".java"):
            continue
        path = os.path.join(dirpath, fn)
        with open(path, "r", encoding="utf-8") as f:
            content = f.read()

        idents = set(OFFSET_RE.findall(content))
        direction_idents = {i for i in idents if is_direction_var(content, i)}
        if not direction_idents:
            continue

        original = content
        def repl(m):
            ident = m.group(1)
            if ident in direction_idents:
                return f".relative({ident})"
            return m.group(0)

        content = OFFSET_RE.sub(repl, content)
        if content != original:
            with open(path, "w", encoding="utf-8") as f:
                f.write(content)
            changed_files += 1
            total += sum(1 for _ in re.finditer(r"\.relative\(", content)) - sum(1 for _ in re.finditer(r"\.relative\(", original))

print(f"Modified {changed_files} files, ~{total} replacements.")
