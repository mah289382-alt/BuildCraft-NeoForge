import os
import re

ROOT = os.path.join("src", "main", "java", "buildcraft")

# 1) no-arg getByteArray()/getIntArray() on ByteArrayTag/IntArrayTag -> getAsByteArray()/getAsIntArray()
NOARG_RENAME = re.compile(r"\.(getByteArray|getIntArray)\(\)")
NOARG_MAP = {"getByteArray": "getAsByteArray", "getIntArray": "getAsIntArray"}

# 2) CompoundTag getByteArray(arg)/getIntArray(arg) (now Optional) -> append .orElse(new X[0])
#    skip if already followed by .orElse(
ARG_CALL = re.compile(r"\.(getByteArray|getIntArray)\(([^()]*)\)(?!\.orElse)")
ARG_DEFAULT = {"getByteArray": "new byte[0]", "getIntArray": "new int[0]"}

# 3) getTagList("name", Constants.NBT.TAG_XXX) / getTagList("name", 10) -> getListOrEmpty("name")
TAGLIST_CALL = re.compile(r'\.getTagList\(\s*("(?:[^"\\]|\\.)*"|[A-Za-z_][\w.]*)\s*,\s*[^()]*\)')

changed_files = 0
total = 0

for dirpath, dirnames, filenames in os.walk(ROOT):
    for fn in filenames:
        if not fn.endswith(".java"):
            continue
        path = os.path.join(dirpath, fn)
        with open(path, "r", encoding="utf-8") as f:
            content = f.read()

        original = content
        n = 0

        def repl_noarg(m):
            return "." + NOARG_MAP[m.group(1)] + "()"
        content, c = NOARG_RENAME.subn(repl_noarg, content)
        n += c

        def repl_arg(m):
            method, arg = m.group(1), m.group(2)
            return f".{method}({arg}).orElse({ARG_DEFAULT[method]})"
        content, c = ARG_CALL.subn(repl_arg, content)
        n += c

        def repl_taglist(m):
            return f".getListOrEmpty({m.group(1)})"
        content, c = TAGLIST_CALL.subn(repl_taglist, content)
        n += c

        if content != original:
            with open(path, "w", encoding="utf-8") as f:
                f.write(content)
            changed_files += 1
            total += n

print(f"Modified {changed_files} files, {total} replacements.")
