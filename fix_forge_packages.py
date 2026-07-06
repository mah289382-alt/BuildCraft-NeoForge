import os
import re

ROOT = os.path.join("src", "main", "java", "buildcraft")

# Confirmed 1:1 package moves (verified against neoforge-26.1.2.75-sources.jar / bus-8.0.5-sources.jar).
# Only includes classes whose source still exists with an equivalent API shape.
IMPORT_MAP = {
    "net.minecraftforge.fml.common.eventhandler.SubscribeEvent": "net.neoforged.bus.api.SubscribeEvent",
    "net.minecraftforge.fml.common.eventhandler.Event": "net.neoforged.bus.api.Event",

    "net.minecraftforge.items.IItemHandler": "net.neoforged.neoforge.items.IItemHandler",
    "net.minecraftforge.items.IItemHandlerModifiable": "net.neoforged.neoforge.items.IItemHandlerModifiable",
    "net.minecraftforge.items.ItemHandlerHelper": "net.neoforged.neoforge.items.ItemHandlerHelper",
    "net.minecraftforge.items.SlotItemHandler": "net.neoforged.neoforge.items.SlotItemHandler",
    "net.minecraftforge.items.wrapper.CombinedInvWrapper": "net.neoforged.neoforge.items.wrapper.CombinedInvWrapper",

    "net.minecraftforge.fluids.FluidStack": "net.neoforged.neoforge.fluids.FluidStack",
    "net.minecraftforge.fluids.FluidUtil": "net.neoforged.neoforge.fluids.FluidUtil",
    "net.minecraftforge.fluids.IFluidTank": "net.neoforged.neoforge.fluids.IFluidTank",
    "net.minecraftforge.fluids.capability.IFluidHandler": "net.neoforged.neoforge.fluids.capability.IFluidHandler",
    "net.minecraftforge.fluids.capability.IFluidHandlerItem": "net.neoforged.neoforge.fluids.capability.IFluidHandlerItem",
    "net.minecraftforge.fluids.FluidTank": "net.neoforged.neoforge.fluids.capability.templates.FluidTank",

    "net.minecraftforge.event.world.BlockEvent": "net.neoforged.neoforge.event.level.BlockEvent",
    "net.minecraftforge.event.world.ChunkWatchEvent": "net.neoforged.neoforge.event.level.ChunkWatchEvent",
    "net.minecraftforge.event.entity.player.ItemTooltipEvent": "net.neoforged.neoforge.event.entity.player.ItemTooltipEvent",
    "net.minecraftforge.client.event.RenderTooltipEvent": "net.neoforged.neoforge.client.event.RenderTooltipEvent",
}

IMPORT_RE = re.compile(r"^import\s+(static\s+)?([\w.]+)(\.\*)?;\s*$")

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
        lines = content.split("\n")
        new_lines = []
        n = 0
        for line in lines:
            m = IMPORT_RE.match(line)
            if m:
                static_kw, fqn, star = m.group(1), m.group(2), m.group(3)
                # handle FQN.Inner forms (e.g. ...eventhandler.Event.Result)
                base = fqn
                suffix = ""
                if base not in IMPORT_MAP:
                    # try stripping trailing .Inner segments
                    parts = base.split(".")
                    for i in range(len(parts) - 1, 0, -1):
                        candidate = ".".join(parts[:i])
                        if candidate in IMPORT_MAP:
                            base = candidate
                            suffix = "." + ".".join(parts[i:])
                            break
                if base in IMPORT_MAP:
                    new_fqn = IMPORT_MAP[base] + suffix
                    new_line = "import " + ("static " if static_kw else "") + new_fqn + (star or "") + ";"
                    new_lines.append(new_line)
                    n += 1
                    continue
            new_lines.append(line)

        if n:
            content = "\n".join(new_lines)
            with open(path, "w", encoding="utf-8") as f:
                f.write(content)
            changed_files += 1
            total += n

print(f"Modified {changed_files} files, {total} import replacements.")
