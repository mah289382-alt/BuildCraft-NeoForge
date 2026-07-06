import os
import re

ROOT = os.path.join("src", "main", "java", "buildcraft")

def find_matching_paren(s, start):
    # s[start] == '('
    depth = 0
    i = start
    while i < len(s):
        c = s[i]
        if c == '(':
            depth += 1
        elif c == ')':
            depth -= 1
            if depth == 0:
                return i
        i += 1
    return -1

def split_top_level_args(s):
    # split s on top-level commas (depth 0), respecting (), [], "", and generic <>
    args = []
    depth = 0
    in_str = False
    cur = []
    i = 0
    while i < len(s):
        c = s[i]
        if in_str:
            cur.append(c)
            if c == '\\' and i + 1 < len(s):
                cur.append(s[i+1])
                i += 2
                continue
            if c == '"':
                in_str = False
            i += 1
            continue
        if c == '"':
            in_str = True
            cur.append(c)
            i += 1
            continue
        if c in '([':
            depth += 1
        elif c in ')]':
            depth -= 1
        if c == ',' and depth == 0:
            args.append(''.join(cur))
            cur = []
            i += 1
            continue
        cur.append(c)
        i += 1
    args.append(''.join(cur))
    return args

changed_files = 0
total_replacements = 0

for dirpath, dirnames, filenames in os.walk(ROOT):
    for fn in filenames:
        if not fn.endswith(".java"):
            continue
        path = os.path.join(dirpath, fn)
        with open(path, "r", encoding="utf-8") as f:
            content = f.read()

        original = content
        out = []
        i = 0
        n = len(content)
        replacements_in_file = 0
        while i < n:
            m = re.compile(r"new Identifier\(").search(content, i)
            if not m:
                out.append(content[i:])
                break
            out.append(content[i:m.start()])
            paren_open = m.end() - 1
            paren_close = find_matching_paren(content, paren_open)
            if paren_close == -1:
                out.append(content[m.start():])
                break
            inner = content[paren_open+1:paren_close]
            args = split_top_level_args(inner)
            args = [a.strip() for a in args]
            if len(args) == 1 and args[0] != "":
                replacement = "Identifier.parse(" + args[0] + ")"
            elif len(args) == 2:
                replacement = "Identifier.fromNamespaceAndPath(" + args[0] + ", " + args[1] + ")"
            else:
                replacement = content[m.start():paren_close+1]
            out.append(replacement)
            replacements_in_file += 1
            i = paren_close + 1

        content = ''.join(out)
        if content != original:
            with open(path, "w", encoding="utf-8") as f:
                f.write(content)
            changed_files += 1
            total_replacements += replacements_in_file

print(f"Modified {changed_files} files, {total_replacements} replacements.")
