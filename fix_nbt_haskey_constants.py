import os
import re

ROOT = os.path.join("src", "main", "java", "buildcraft")

# Constants.NBT.TAG_X -> instanceof check class name
TYPE_TO_CLASS = {
    "TAG_BYTE": "ByteTag",
    "TAG_SHORT": "ShortTag",
    "TAG_INT": "IntTag",
    "TAG_LONG": "LongTag",
    "TAG_FLOAT": "FloatTag",
    "TAG_DOUBLE": "DoubleTag",
    "TAG_BYTE_ARRAY": "ByteArrayTag",
    "TAG_STRING": "StringTag",
    "TAG_LIST": "ListTag",
    "TAG_COMPOUND": "CompoundTag",
    "TAG_INT_ARRAY": "IntArrayTag",
    "TAG_LONG_ARRAY": "LongArrayTag",
    "TAG_ANY_NUMERIC": "NumericTag",
}

# .hasKey(KEY, Constants.NBT.TAG_X) -> .get(KEY) instanceof XTag
HASKEY_RE = re.compile(
    r'\.hasKey\(\s*("(?:[^"\\]|\\.)*"|[A-Za-z_][\w.]*)\s*,\s*Constants\.NBT\.(' + "|".join(TYPE_TO_CLASS) + r')\s*\)'
)

# standalone Constants.NBT.TAG_X (not TAG_ANY_NUMERIC) -> Tag.TAG_X
STANDALONE_RE = re.compile(r'Constants\.NBT\.(TAG_(?!ANY_NUMERIC)\w+)')

NBT_PKG_CLASSES = set(TYPE_TO_CLASS.values())

changed_files = 0
total = 0

for dirpath, dirnames, filenames in os.walk(ROOT):
    for fn in filenames:
        if not fn.endswith(".java"):
            continue
        path = os.path.join(dirpath, fn)
        with open(path, "r", encoding="utf-8") as f:
            content = f.read()

        if "Constants.NBT" not in content:
            continue

        original = content
        used_classes = set()

        def repl_haskey(m):
            key, typ = m.group(1), m.group(2)
            cls = TYPE_TO_CLASS[typ]
            used_classes.add(cls)
            return f".get({key}) instanceof {cls}"

        content = HASKEY_RE.sub(repl_haskey, content)

        used_tag_const_holder = [False]
        def repl_standalone(m):
            used_tag_const_holder[0] = True
            return f"Tag.{m.group(1)}"

        content = STANDALONE_RE.sub(repl_standalone, content)
        used_tag_const = used_tag_const_holder[0]

        if content == original:
            continue

        # Remove the now-unused forge Constants import
        if "Constants.NBT" not in content and "Constants." not in content.replace(
            "import net.minecraftforge.common.util.Constants;", ""
        ):
            content = re.sub(r"import net\.minecraftforge\.common\.util\.Constants;\n", "", content)

        # Add needed nbt imports if not already present
        needed_imports = set()
        for cls in used_classes:
            if f"import net.minecraft.nbt.{cls};" not in content and not re.search(
                rf"\bclass {cls}\b", content
            ):
                needed_imports.add(cls)
        if used_tag_const and "import net.minecraft.nbt.Tag;" not in content:
            needed_imports.add("Tag")

        if needed_imports:
            # insert after the last existing net.minecraft.nbt.* import, or after package decl
            lines = content.split("\n")
            insert_idx = None
            for i, line in enumerate(lines):
                if line.startswith("import net.minecraft.nbt."):
                    insert_idx = i + 1
            if insert_idx is None:
                for i, line in enumerate(lines):
                    if line.startswith("import "):
                        insert_idx = i
                        break
            if insert_idx is None:
                insert_idx = 1
            for cls in sorted(needed_imports):
                lines.insert(insert_idx, f"import net.minecraft.nbt.{cls};")
                insert_idx += 1
            content = "\n".join(lines)

        with open(path, "w", encoding="utf-8") as f:
            f.write(content)
        changed_files += 1
        total += 1

print(f"Modified {changed_files} files.")
