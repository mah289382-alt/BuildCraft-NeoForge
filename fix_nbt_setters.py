import os
import re

ROOT = os.path.join("src", "main", "java", "buildcraft")

# Safe 1:1 method renames on CompoundTag - same arg count/shape, names are
# NBT-specific and don't collide with other classes (Configuration, Property, etc.)
RENAMES = {
    "setTag": "put",
    "setTagList": "put",
    "setByteArray": "putByteArray",
    "setIntArray": "putIntArray",
    "setBoolean": "putBoolean",
    "setInteger": "putInt",
    "setLong": "putLong",
    "setDouble": "putDouble",
    "setFloat": "putFloat",
    "setByte": "putByte",
    "setShort": "putShort",
    "setString": "putString",
    "getCompoundTag": "getCompoundOrEmpty",
    "removeTag": "remove",
}

# Build single regex: \.(setTag|setByte|...)\(
pattern = re.compile(r"\.(" + "|".join(re.escape(k) for k in RENAMES) + r")\(")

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
            return "." + RENAMES[m.group(1)] + "("

        new_content, n = pattern.subn(repl, content)
        if n:
            with open(path, "w", encoding="utf-8") as f:
                f.write(new_content)
            changed_files += 1
            total += n

print(f"Modified {changed_files} files, {total} replacements.")
