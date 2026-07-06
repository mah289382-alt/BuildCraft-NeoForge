/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.container;

import java.io.IOException;
import java.util.stream.IntStream;

import javax.annotation.Nullable;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import buildcraft.api.filler.IFillerPattern;

import buildcraft.lib.gui.ContainerBC_Neptune;
import buildcraft.lib.misc.MessageUtil;
import buildcraft.lib.net.IPayloadWriter;
import buildcraft.lib.net.PacketBufferBC;
import buildcraft.lib.statement.FullStatement;

import buildcraft.builders.filler.FillerType;

public interface IContainerFilling {
    Player getPlayer();

    void sendMessage(int id, IPayloadWriter writer);

    FullStatement<IFillerPattern> getPatternStatementClient();

    FullStatement<IFillerPattern> getPatternStatement();

    boolean isInverted();

    void setInverted(boolean value);

    default boolean isLocked() {
        return false;
    }

    void valuesChanged();

    /** {@code Level} implements {@code AutoCloseable} now (closed by the server on unload), but that's purely
     * an internal lifecycle detail - calling code reading {@link Player#level()} should never try to close it
     * itself, so the "resource not used in try-with-resources" inspection is a false positive here (same as
     * elsewhere in this port, e.g. {@code Tank#transferStackToTank}). */
    @SuppressWarnings("resource")
    default void init() {
        if (!getPlayer().level().isClientSide()) {
            MessageUtil.doDelayedServer(this::sendData);
        }
    }

    @SuppressWarnings("resource")
    default void sendData() {
        sendMessage(ContainerBC_Neptune.NET_DATA, buffer -> {
            (getPlayer().level().isClientSide()
                ? getPatternStatementClient()
                : getPatternStatement()).writeToBuffer(buffer);
            buffer.writeBoolean(isInverted());
        });
    }

    default void onStatementChange() {
        sendData();
    }

    default void sendInverted(boolean value) {
        setInverted(value);
        sendData();
    }

    /** <b>Porting note:</b> the {@code ContainerBC_Neptune#readMessage} override point this implements doesn't
     * declare {@code throws IOException} (see its javadoc), but {@link FullStatement#readFromBuffer} does -
     * wrapped here and rethrown unchecked, matching the same choice already made for {@code
     * MessageUpdateTile#HANDLER}. */
    default void readMessage(int id, PacketBufferBC buffer, boolean isClientSide, @Nullable ServerPlayer sender) {
        try {
            if (!isClientSide) {
                if (id == ContainerBC_Neptune.NET_DATA) {
                    if (isLocked()) {
                        new FullStatement<>(
                            FillerType.INSTANCE,
                            4,
                            (unusedStatement, unusedParamIndex) -> {
                            }
                        ).readFromBuffer(buffer);
                    } else {
                        getPatternStatement().readFromBuffer(buffer);
                    }
                    setInverted(buffer.readBoolean());
                    valuesChanged();
                    sendData();
                }
            } else {
                if (id == ContainerBC_Neptune.NET_DATA) {
                    getPatternStatement().readFromBuffer(buffer);
                    setInverted(buffer.readBoolean());
                    getPatternStatementClient().set(getPatternStatement().get());
                    IntStream.range(0, 4).forEach(i ->
                        getPatternStatementClient().getParamRef(i).set(getPatternStatement().getParamRef(i).get())
                    );
                    valuesChanged();
                }
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
