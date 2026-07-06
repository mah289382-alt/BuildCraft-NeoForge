/*
 * Copyright (c) 2017 SpaceToad and the BuildCraft team
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was not
 * distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/
 */

package buildcraft.builders.snapshot;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ExplosionParticleInfo;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.Difficulty;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.clock.ClockManager;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.crafting.RecipeAccess;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FuelValues;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkSource;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.ticks.LevelTickAccess;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.entity.LevelEntityGetter;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.WritableLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Scoreboard;


import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ColorResolver;

import buildcraft.api.schematics.ISchematicBlock;

/** <b>Porting note:</b> implements {@link BlockAndTintGetter} (on top of {@code Level}) so this can be passed
 * directly to {@code ModelBlockRenderer.tesselateBlock} for the GUI blueprint preview ({@code GuiSnapshotRenderer})
 * - {@code Level}/{@code LevelReader} only goes up to {@code BlockAndLightGetter}, missing the two
 * rendering-specific methods {@code BlockAndTintGetter} adds. Biome tinting isn't meaningful for a snapshot that
 * isn't placed in any real biome, so {@link #getBlockTint} returns -1 (no tint, same default as
 * {@code BlockAndTintGetter.EMPTY}) rather than trying to fake one. */
@SuppressWarnings({ "NullableProblems", "resource" })

public class FakeWorld extends Level implements BlockAndTintGetter {
    public static final BlockPos BLUEPRINT_OFFSET = new BlockPos(0, 127, 0);

    private final FakeChunkProvider fakeChunkProvider;
    private final TickRateManager tickRateManager = new TickRateManager();
    private final Scoreboard scoreboard = new Scoreboard();

    @SuppressWarnings("DataFlowIssue")
    public FakeWorld() {
        super(
            new FakeLevelData(),
            Level.OVERWORLD,
            Minecraft.getInstance().level.registryAccess(),
            Minecraft.getInstance().level.dimensionTypeRegistration(),
            true,   // isClientSide
            false,  // isDebug
            0L,     // biomeZoomSeed
            0       // maxChainedNeighborUpdates
        );
        this.fakeChunkProvider = new FakeChunkProvider(this);
    }

    private ClientLevel realLevel() {
        return Minecraft.getInstance().level;
    }

    @Override
    public CardinalLighting cardinalLighting() {
        return CardinalLighting.DEFAULT;
    }

    @Override
    public int getBlockTint(BlockPos pos, ColorResolver color) {
        return -1;
    }

    public void clear() {
        fakeChunkProvider.chunks.clear();
    }

    public void uploadSnapshot(Snapshot snapshot) {
        for (int z = 0; z < snapshot.size.getZ(); z++) {
            for (int y = 0; y < snapshot.size.getY(); y++) {
                for (int x = 0; x < snapshot.size.getX(); x++) {
                    BlockPos pos = new BlockPos(x, y, z).offset(BLUEPRINT_OFFSET);
                    if (snapshot instanceof Blueprint blueprint) {
                        ISchematicBlock schematicBlock = blueprint.palette
                            .get(blueprint.data[snapshot.posToIndex(x, y, z)]);
                        if (!schematicBlock.isAir()) {
                            schematicBlock.buildWithoutChecks(this, pos);
                        }
                    }
                    if (snapshot instanceof Template template) {
                        if (template.data.get(snapshot.posToIndex(x, y, z))) {
                            setBlock(pos, Blocks.QUARTZ_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                        }
                    }
                }
            }
        }
        if (snapshot instanceof Blueprint blueprint) {
            blueprint.entities.forEach(schematicEntity ->
                schematicEntity.buildWithoutChecks(this, BLUEPRINT_OFFSET)
            );
        }
    }

    // --- ChunkSource ---

    @Override
    public ChunkSource getChunkSource() {
        return fakeChunkProvider;
    }

    // --- Level abstract methods ---

    @Override
    public void sendBlockUpdated(BlockPos pos, BlockState oldState, BlockState newState, int flags) {}

    @Override
    public void playSeededSound(@Nullable Entity entity, double x, double y, double z,
            Holder<SoundEvent> sound, SoundSource source, float volume, float pitch, long seed) {}

    @Override
    public void playSeededSound(@Nullable Entity entity, Entity target,
            Holder<SoundEvent> sound, SoundSource source, float volume, float pitch, long seed) {}

    @Override
    public void explode(@Nullable Entity source, @Nullable DamageSource damageSource,
            @Nullable ExplosionDamageCalculator calculator,
            double x, double y, double z, float radius, boolean fire,
            ExplosionInteraction interaction,
            ParticleOptions smallParticle, ParticleOptions largeParticle,
            WeightedList<ExplosionParticleInfo> explosionParticles,
            Holder<SoundEvent> explosionSound) {}

    @Override
    public String gatherChunkSourceStats() {
        return fakeChunkProvider.gatherStats();
    }

    @Override
    public void setRespawnData(@Nullable LevelData.RespawnData data) {}

    @Nullable
    @Override
    public LevelData.RespawnData getRespawnData() {
        return LevelData.RespawnData.DEFAULT;
    }

    @Nullable
    @Override
    public Entity getEntity(int id) {
        return null;
    }

    @Override
    public Collection<EnderDragonPart> dragonParts() {
        return Collections.emptyList();
    }

    @Override
    public TickRateManager tickRateManager() {
        return tickRateManager;
    }

    @Nullable
    @Override
    public MapItemSavedData getMapData(MapId mapId) {
        return null;
    }

    @Override
    public void destroyBlockProgress(int id, BlockPos pos, int progress) {}

    @Override
    public Scoreboard getScoreboard() {
        return scoreboard;
    }

    @Nullable
    @Override
    public RecipeAccess recipeAccess() {
        return null;
    }

    @Override
    protected LevelEntityGetter<Entity> getEntities() {
        return new LevelEntityGetter<>() {
            @Override public @Nullable Entity get(int id) { return null; }
            @Override public @Nullable Entity get(UUID uuid) { return null; }
            @Override public Iterable<Entity> getAll() { return Collections.emptyList(); }
            @Override public <U extends Entity> void get(EntityTypeTest<Entity, U> test, AbortableIterationConsumer<U> consumer) {}
            @Override public void get(AABB aabb, Consumer<Entity> consumer) {}
            @Override public <U extends Entity> void get(EntityTypeTest<Entity, U> test, AABB aabb, AbortableIterationConsumer<U> consumer) {}
        };
    }

    @Override
    public WorldBorder getWorldBorder() {
        return realLevel().getWorldBorder();
    }

    @Override
    public List<? extends Player> players() {
        return Collections.emptyList();
    }

    @Override
    public LevelTickAccess<Block> getBlockTicks() {
        return realLevel().getBlockTicks();
    }

    @Override
    public LevelTickAccess<Fluid> getFluidTicks() {
        return realLevel().getFluidTicks();
    }

    @Override
    public net.minecraft.world.flag.FeatureFlagSet enabledFeatures() {
        return realLevel().enabledFeatures();
    }

    @Override
    public int getSeaLevel() {
        return 63;
    }

    @Override
    public Holder<Biome> getUncachedNoiseBiome(int x, int y, int z) {
        return realLevel().getUncachedNoiseBiome(x, y, z);
    }

    @Override
    public ClockManager clockManager() {
        return realLevel().clockManager();
    }

    @Override
    public EnvironmentAttributeSystem environmentAttributes() {
        return realLevel().environmentAttributes();
    }

    @Override
    public PotionBrewing potionBrewing() {
        return realLevel().potionBrewing();
    }

    @Override
    public FuelValues fuelValues() {
        return realLevel().fuelValues();
    }

    // --- LevelAccessor abstract methods not implemented by Level ---

    @Override
    public void levelEvent(@Nullable Entity entity, int type, BlockPos pos, int data) {}

    @Override
    public void gameEvent(Holder<GameEvent> event, Vec3 pos, GameEvent.Context context) {}

    // --- WritableLevelData inner impl ---

    private static class FakeLevelData implements WritableLevelData {
        @Override
        public LevelData.RespawnData getRespawnData() {
            return LevelData.RespawnData.DEFAULT;
        }

        @Override
        public long getGameTime() {
            return 0;
        }

        @Override
        public boolean isHardcore() {
            return false;
        }

        @Override
        public Difficulty getDifficulty() {
            return Difficulty.PEACEFUL;
        }

        @Override
        public boolean isDifficultyLocked() {
            return false;
        }

        @Override
        public void setSpawn(LevelData.RespawnData data) {}
    }
}
