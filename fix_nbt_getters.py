import os
import re

ROOT = os.path.join("src", "main", "java", "buildcraft")

# old NBT getter (1-arg, string-literal key) -> (new method, default literal)
GETTER_DEFAULTS = {
    "getBoolean": ("getBooleanOr", "false"),
    "getInteger": ("getIntOr", "0"),
    "getString": ("getStringOr", '""'),
    "getByte": ("getByteOr", "(byte) 0"),
    "getLong": ("getLongOr", "0L"),
    "getDouble": ("getDoubleOr", "0.0"),
    "getFloat": ("getFloatOr", "0.0F"),
    "getShort": ("getShortOr", "(short) 0"),
}

# Match .methodName("key literal") where the call has exactly one string-literal arg
pattern = re.compile(
    r'\.(' + "|".join(GETTER_DEFAULTS) + r')\((\"(?:[^\"\\]|\\.)*\")\)'
)

changed_files = 0
total = 0

for dirpath, dirnames, filenames in os.walk(ROOT):
    for fn in filenames:
        if not fn.endswith(".java"):
            continue
        path = os.path.join(dirpath, fn)
        with open(path, "r", encoding="utf-8") as f:
            content = f.read()

        def repl(m):
            method, key = m.group(1), m.group(2)
            new_method, default = GETTER_DEFAULTS[method]
            return f".{new_method}({key}, {default})"

        new_content, n = pattern.subn(repl, content)
        if n:
            with open(path, "w", encoding="utf-8") as f:
                f.write(new_content)
            changed_files += 1
            total += n

print(f"Modified {changed_files} files, {total} replacements.")
