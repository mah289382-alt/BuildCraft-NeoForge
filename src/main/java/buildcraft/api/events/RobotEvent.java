/** Copyright (c) 2011-2015, SpaceToad and the BuildCraft Team http://www.mod-buildcraft.com
 *
 * The BuildCraft API is distributed under the terms of the MIT License. Please check the contents of the license, which
 * should be located as "LICENSE.API" in the BuildCraft source code distribution. */
package buildcraft.api.events;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

import buildcraft.api.robots.EntityRobotBase;

/**
 * <b>Porting note:</b> {@code Player} → {@code Player}, {@code net.minecraft.item.ItemStack} →
 * {@code net.minecraft.world.item.ItemStack}; {@code @Cancelable} + {@code net.minecraftforge.fml.common.eventhandler.Event}
 * → {@code net.neoforged.bus.api.Event} + {@code implements ICancellableEvent}.
 */
public abstract class RobotEvent extends Event {
    public final EntityRobotBase robot;

    public RobotEvent(EntityRobotBase robot) {
        this.robot = robot;
    }

    public static class Place extends RobotEvent implements ICancellableEvent {
        public final Player player;

        public Place(EntityRobotBase robot, Player player) {
            super(robot);
            this.player = player;
        }
    }

    public static class Interact extends RobotEvent implements ICancellableEvent {
        public final Player player;
        public final ItemStack item;

        public Interact(EntityRobotBase robot, Player player, ItemStack item) {
            super(robot);
            this.player = player;
            this.item = item;
        }
    }

    public static class Dismantle extends RobotEvent implements ICancellableEvent {
        public final Player player;

        public Dismantle(EntityRobotBase robot, Player player) {
            super(robot);
            this.player = player;
        }
    }
}
