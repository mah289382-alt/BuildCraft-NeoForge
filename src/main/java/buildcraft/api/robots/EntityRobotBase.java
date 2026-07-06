/** Copyright (c) 2011-2015, SpaceToad and the BuildCraft Team http://www.mod-buildcraft.com
 *
 * The BuildCraft API is distributed under the terms of the MIT License. Please check the contents of the license, which
 * should be located as "LICENSE.API" in the BuildCraft source code distribution. */
package buildcraft.api.robots;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import buildcraft.api.boards.RedstoneBoardRobot;
import buildcraft.api.core.IFluidHandlerAdv;
import buildcraft.api.core.IZone;
import buildcraft.api.mj.MjAPI;
import buildcraft.api.mj.MjBattery;

/**
 * <b>Porting note (Forge 1.12.2 → NeoForge 1.21+):</b>
 * <ul>
 *   <li>{@code EntityLiving(Level)} → {@code PathfinderMob(EntityType, Level)}</li>
 *   <li>{@code net.minecraft.entity.Entity} → {@code net.minecraft.world.entity.Entity}</li>
 *   <li>{@code net.minecraft.entity.EntityLiving} → {@code net.minecraft.world.entity.PathfinderMob}</li>
 *   <li>{@code net.minecraft.item.ItemStack} → {@code net.minecraft.world.item.ItemStack}</li>
 *   <li>{@code BlockEntity} → {@code BlockEntity}</li>
 *   <li>{@code Level} → {@code Level}</li>
 *   <li>{@code net.minecraftforge.items.IItemHandler} → NeoForge's newer {@code ResourceHandler<ItemResource>}
 *       (the old {@code IItemHandler} is deprecated for removal) - <b>except</b> this class no longer
 *       {@code implements} it directly. {@code ResourceHandler} is a plain interface (not specialized per
 *       resource type at the JVM level), so a single class cannot implement both {@code
 *       ResourceHandler<ItemResource>} and {@code ResourceHandler<FluidResource>} (the latter coming in via
 *       {@link IFluidHandlerAdv}) at once - Java disallows inheriting the same generic interface twice with
 *       different type arguments. Since no subclasses exist anywhere in this codebase yet (the robots module
 *       isn't ported), there's nothing real depending on item-handler access through this exact interface
 *       today; whoever ports the robots module will need to expose item access some other way (e.g. a
 *       dedicated {@code getInventory(): ResourceHandler<ItemResource>} accessor) rather than implementing the
 *       interface directly on this class.</li>
 *   <li>Constructor now requires {@code EntityType} — robots module must register an EntityType for the robot.</li>
 * </ul>
 */
public abstract class EntityRobotBase extends PathfinderMob implements IFluidHandlerAdv {

    public static final long MAX_POWER = 5000 * MjAPI.MJ;
    public static final long SAFETY_POWER = MAX_POWER / 5;
    public static final long SHUTDOWN_POWER = 0;
    public static final long NULL_ROBOT_ID = Long.MAX_VALUE;

    public EntityRobotBase(EntityType<? extends EntityRobotBase> type, Level level) {
        super(type, level);
    }

    public abstract void setItemInUse(ItemStack stack);

    public abstract void setItemActive(boolean b);

    public abstract boolean isMoving();

    public abstract DockingStation getLinkedStation();

    public abstract RedstoneBoardRobot getBoard();

    public abstract void aimItemAt(float yaw, float pitch);

    public abstract void aimItemAt(BlockPos pos);

    public abstract float getAimYaw();

    public abstract float getAimPitch();

    public long getPower() {
        return getBattery().getStored();
    }

    public abstract MjBattery getBattery();

    public abstract DockingStation getDockingStation();

    public abstract void dock(DockingStation station);

    public abstract void undock();

    public abstract IZone getZoneToWork();

    public abstract IZone getZoneToLoadUnload();

    public abstract boolean containsItems();

    public abstract boolean hasFreeSlot();

    public abstract void unreachableEntityDetected(Entity entity);

    public abstract boolean isKnownUnreachable(Entity entity);

    public abstract long getRobotId();

    public abstract IRobotRegistry getRegistry();

    public abstract void releaseResources();

    public abstract void onChunkUnload();

    public abstract ItemStack receiveItem(BlockEntity tile, ItemStack stack);

    public abstract void setMainStation(DockingStation station);
}
