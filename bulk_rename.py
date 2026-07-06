import os
import re

ROOT = os.path.join("src", "main", "java", "buildcraft")

# old FQN -> new FQN (import line rewrite)
IMPORT_MAP = {
    "net.minecraft.item.ItemStack": "net.minecraft.world.item.ItemStack",
    "net.minecraft.util.EnumFacing": "net.minecraft.core.Direction",
    "net.minecraft.util.EnumFacing.Axis": "net.minecraft.core.Direction.Axis",
    "net.minecraft.util.EnumFacing.AxisDirection": "net.minecraft.core.Direction.AxisDirection",
    "net.minecraft.util.math.BlockPos": "net.minecraft.core.BlockPos",
    "net.minecraft.world.World": "net.minecraft.world.level.Level",
    "net.minecraft.entity.player.EntityPlayer": "net.minecraft.world.entity.player.Player",
    "net.minecraft.util.ResourceLocation": "net.minecraft.resources.Identifier",
    "net.minecraft.nbt.NBTTagCompound": "net.minecraft.nbt.CompoundTag",
    "net.minecraft.block.state.IBlockState": "net.minecraft.world.level.block.state.BlockState",
    "net.minecraft.tileentity.TileEntity": "net.minecraft.world.level.block.entity.BlockEntity",
    "net.minecraft.util.NonNullList": "net.minecraft.core.NonNullList",
    "net.minecraft.item.EnumDyeColor": "net.minecraft.world.item.DyeColor",
    "net.minecraft.util.math.Vec3d": "net.minecraft.world.phys.Vec3",
    "net.minecraft.util.EnumHand": "net.minecraft.world.InteractionHand",
    "net.minecraft.client.renderer.BufferBuilder": "com.mojang.blaze3d.vertex.BufferBuilder",
    "net.minecraft.item.Item": "net.minecraft.world.item.Item",
    "net.minecraft.block.material.Material": "net.minecraft.world.level.material.Material",
    "net.minecraft.util.math.AxisAlignedBB": "net.minecraft.world.phys.AABB",
    "net.minecraft.profiler.Profiler": "net.minecraft.util.profiling.ProfilerFiller",
    "net.minecraft.block.Block": "net.minecraft.world.level.block.Block",
    "net.minecraft.client.renderer.block.model.BakedQuad": "net.minecraft.client.resources.model.geometry.BakedQuad",
    "net.minecraft.util.EnumActionResult": "net.minecraft.world.InteractionResult",
    "net.minecraft.init.Blocks": "net.minecraft.world.level.block.Blocks",
    "net.minecraft.world.IBlockAccess": "net.minecraft.world.level.BlockGetter",
    "net.minecraft.entity.EntityLivingBase": "net.minecraft.world.entity.LivingEntity",
    "net.minecraft.nbt.NBTTagList": "net.minecraft.nbt.ListTag",
    "net.minecraft.client.renderer.vertex.DefaultVertexFormats": "com.mojang.blaze3d.vertex.DefaultVertexFormat",
    "net.minecraft.block.properties.IProperty": "net.minecraft.world.level.block.state.properties.Property",
    "net.minecraft.util.text.TextFormatting": "net.minecraft.ChatFormatting",
    "net.minecraft.util.JsonUtils": "net.minecraft.util.GsonHelper",
    "net.minecraft.creativetab.CreativeTabs": "net.minecraft.world.item.CreativeModeTab",
    "net.minecraft.util.math.RayTraceResult": "net.minecraft.world.phys.HitResult",
    "net.minecraft.entity.Entity": "net.minecraft.world.entity.Entity",
    "net.minecraft.nbt.NBTBase": "net.minecraft.nbt.Tag",
    "net.minecraft.item.crafting.IRecipe": "net.minecraft.world.item.crafting.Recipe",
    "net.minecraft.client.gui.FontRenderer": "net.minecraft.client.gui.Font",
    "net.minecraft.world.WorldServer": "net.minecraft.server.level.ServerLevel",
    "net.minecraft.inventory.Slot": "net.minecraft.world.inventory.Slot",
    "net.minecraft.util.math.MathHelper": "net.minecraft.util.Mth",
    "net.minecraft.item.crafting.Ingredient": "net.minecraft.world.item.crafting.Ingredient",
    "net.minecraft.client.renderer.Tessellator": "com.mojang.blaze3d.vertex.Tesselator",
    "net.minecraft.inventory.InventoryCrafting": "net.minecraft.world.inventory.CraftingContainer",
    "net.minecraft.init.Items": "net.minecraft.world.item.Items",
    "net.minecraft.world.biome.Biome": "net.minecraft.world.level.biome.Biome",
    "net.minecraft.util.math.ChunkPos": "net.minecraft.world.level.ChunkPos",
    "net.minecraft.util.Rotation": "net.minecraft.world.level.block.Rotation",
    "net.minecraft.entity.player.EntityPlayerMP": "net.minecraft.server.level.ServerPlayer",
    "net.minecraft.client.util.ITooltipFlag": "net.minecraft.world.item.TooltipFlag",
    "net.minecraft.nbt.NBTUtil": "net.minecraft.nbt.NbtUtils",
    "net.minecraft.entity.item.EntityItem": "net.minecraft.world.entity.item.ItemEntity",
    "net.minecraft.client.resources.IResourceManager": "net.minecraft.server.packs.resources.ResourceManager",
    "net.minecraft.world.chunk.Chunk": "net.minecraft.world.level.chunk.LevelChunk",
    "net.minecraft.inventory.IInventory": "net.minecraft.world.Container",
    "net.minecraft.client.resources.I18n": "net.minecraft.client.resources.language.I18n",
    "net.minecraft.block.state.BlockStateContainer": "net.minecraft.world.level.block.state.StateDefinition",
    "net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer": "net.minecraft.client.renderer.blockentity.BlockEntityRenderer",
    "net.minecraft.client.gui.GuiScreen": "net.minecraft.client.gui.screens.Screen",
    "net.minecraft.nbt.NBTTagString": "net.minecraft.nbt.StringTag",
    "net.minecraft.nbt.NBTTagInt": "net.minecraft.nbt.IntTag",
    "net.minecraft.nbt.NBTTagByteArray": "net.minecraft.nbt.ByteArrayTag",
    "net.minecraft.nbt.NBTTagIntArray": "net.minecraft.nbt.IntArrayTag",
    "net.minecraft.nbt.NBTTagShort": "net.minecraft.nbt.ShortTag",
    "net.minecraft.nbt.NBTTagLong": "net.minecraft.nbt.LongTag",
    "net.minecraft.nbt.NBTTagFloat": "net.minecraft.nbt.FloatTag",
    "net.minecraft.nbt.NBTTagDouble": "net.minecraft.nbt.DoubleTag",
    "net.minecraft.nbt.NBTTagByte": "net.minecraft.nbt.ByteTag",
    "net.minecraft.item.ItemBlock": "net.minecraft.world.item.BlockItem",
    "net.minecraft.world.Explosion": "net.minecraft.world.level.Explosion",
    "net.minecraft.util.math.Vec3i": "net.minecraft.core.Vec3i",
    "net.minecraft.util.EnumParticleTypes": "net.minecraft.core.particles.ParticleTypes",
    "net.minecraft.inventory.Container": "net.minecraft.world.inventory.AbstractContainerMenu",
    "net.minecraft.client.renderer.vertex.VertexFormat": "com.mojang.blaze3d.vertex.VertexFormat",
    "net.minecraft.client.gui.GuiTextField": "net.minecraft.client.gui.components.EditBox",
    "net.minecraft.util.SoundCategory": "net.minecraft.sounds.SoundSource",
    "net.minecraft.util.IStringSerializable": "net.minecraft.util.StringRepresentable",
    "net.minecraft.util.EnumBlockRenderType": "net.minecraft.world.level.block.RenderShape",
    "net.minecraft.inventory.EntityEquipmentSlot": "net.minecraft.world.entity.EquipmentSlot",
}

# old simple name -> new simple name (whole-file token rename)
TOKEN_MAP = {
    "EnumFacing": "Direction",
    "World": "Level",
    "EntityPlayer": "Player",
    "ResourceLocation": "Identifier",
    "NBTTagCompound": "CompoundTag",
    "IBlockState": "BlockState",
    "TileEntity": "BlockEntity",
    "EnumDyeColor": "DyeColor",
    "Vec3d": "Vec3",
    "EnumHand": "InteractionHand",
    "AxisAlignedBB": "AABB",
    "Profiler": "ProfilerFiller",
    "EnumActionResult": "InteractionResult",
    "IBlockAccess": "BlockGetter",
    "EntityLivingBase": "LivingEntity",
    "NBTTagList": "ListTag",
    "DefaultVertexFormats": "DefaultVertexFormat",
    "IProperty": "Property",
    "TextFormatting": "ChatFormatting",
    "JsonUtils": "GsonHelper",
    "CreativeTabs": "CreativeModeTab",
    "RayTraceResult": "HitResult",
    "NBTBase": "Tag",
    "IRecipe": "Recipe",
    "FontRenderer": "Font",
    "WorldServer": "ServerLevel",
    "MathHelper": "Mth",
    "Tessellator": "Tesselator",
    "InventoryCrafting": "CraftingContainer",
    "EntityPlayerMP": "ServerPlayer",
    "ITooltipFlag": "TooltipFlag",
    "NBTUtil": "NbtUtils",
    "EntityItem": "ItemEntity",
    "IResourceManager": "ResourceManager",
    "Chunk": "LevelChunk",
    "IInventory": "Container",
    "BlockStateContainer": "StateDefinition",
    "TileEntitySpecialRenderer": "BlockEntityRenderer",
    "GuiScreen": "Screen",
    "NBTTagString": "StringTag",
    "NBTTagInt": "IntTag",
    "NBTTagByteArray": "ByteArrayTag",
    "NBTTagIntArray": "IntArrayTag",
    "NBTTagShort": "ShortTag",
    "NBTTagLong": "LongTag",
    "NBTTagFloat": "FloatTag",
    "NBTTagDouble": "DoubleTag",
    "NBTTagByte": "ByteTag",
    "ItemBlock": "BlockItem",
    "EnumParticleTypes": "ParticleTypes",
    "Container": "AbstractContainerMenu",
    "GuiTextField": "EditBox",
    "SoundCategory": "SoundSource",
    "IStringSerializable": "StringRepresentable",
    "EnumBlockRenderType": "RenderShape",
    "EntityEquipmentSlot": "EquipmentSlot",
}

TOKEN_RE = re.compile(r"\b(" + "|".join(re.escape(k) for k in TOKEN_MAP.keys()) + r")\b")
IMPORT_RE = re.compile(r"^import (static )?([a-zA-Z0-9_.]+);$")

changed_files = 0
total_files = 0

for dirpath, dirnames, filenames in os.walk(ROOT):
    for fn in filenames:
        if not fn.endswith(".java"):
            continue
        total_files += 1
        path = os.path.join(dirpath, fn)
        with open(path, "r", encoding="utf-8") as f:
            content = f.read()

        original = content
        lines = content.split("\n")
        new_lines = []
        for line in lines:
            m = IMPORT_RE.match(line)
            if m and not m.group(1):
                fqn = m.group(2)
                if fqn in IMPORT_MAP:
                    new_lines.append("import " + IMPORT_MAP[fqn] + ";")
                    continue
            new_lines.append(line)
        content = "\n".join(new_lines)

        # token rename across whole file
        content = TOKEN_RE.sub(lambda m: TOKEN_MAP[m.group(1)], content)

        # dedupe consecutive duplicate import lines (keep order, remove exact dup imports anywhere)
        lines = content.split("\n")
        seen_imports = set()
        deduped = []
        for line in lines:
            if line.startswith("import ") and line.endswith(";"):
                if line in seen_imports:
                    continue
                seen_imports.add(line)
            deduped.append(line)
        content = "\n".join(deduped)

        if content != original:
            with open(path, "w", encoding="utf-8") as f:
                f.write(content)
            changed_files += 1

print(f"Scanned {total_files} files, modified {changed_files} files.")
