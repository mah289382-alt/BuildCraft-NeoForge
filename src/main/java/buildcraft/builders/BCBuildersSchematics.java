package buildcraft.builders;

import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.StreamSupport;

import javax.annotation.Nonnull;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import buildcraft.api.schematics.ISchematicBlock;
import buildcraft.api.schematics.SchematicBlockContext;
import buildcraft.api.schematics.SchematicBlockFactoryRegistry;
import buildcraft.api.schematics.SchematicEntityFactoryRegistry;

import buildcraft.builders.snapshot.SchematicBlockAir;
import buildcraft.builders.snapshot.SchematicBlockDefault;
import buildcraft.builders.snapshot.SchematicBlockError;
import buildcraft.builders.snapshot.SchematicBlockFluid;
import buildcraft.builders.snapshot.SchematicEntityDefault;

public class BCBuildersSchematics {
    public static void preInit() {
        registerSchematicFactory("air", 0, SchematicBlockAir::predicate, SchematicBlockAir::new);
        registerSchematicFactory("default", 100, SchematicBlockDefault::predicate, SchematicBlockDefault::new);
        registerSchematicFactory("fluid", 200, SchematicBlockFluid::predicate, SchematicBlockFluid::new);
        // Never matched while scanning the world - only ever constructed directly as a deserialization
        // fallback (see SchematicBlockError's own class javadoc) or by the registry's own re-serialization
        // bookkeeping. Still needs a real registration so both of those paths can find it by name/class.
        registerSchematicFactory(SchematicBlockError.FACTORY_NAME, 1000, c -> false, SchematicBlockError::new);

        registerSchematicFactory("banner", 300, c -> c.block instanceof BannerBlock, BCBuildersSchematics::getBanner);
        registerSchematicFactory("vine", 300, c -> c.block instanceof VineBlock, BCBuildersSchematics::getVine);

        SchematicEntityFactoryRegistry.registerFactory("default", 100, SchematicEntityDefault::predicate,
            SchematicEntityDefault::new);
    }

    private static <S extends ISchematicBlock> void registerSchematicFactory(String name, int priority,
        Predicate<SchematicBlockContext> predicate, Supplier<S> supplier) {
        SchematicBlockFactoryRegistry.registerFactory(name, priority, predicate, supplier);
    }

    private static SchematicBlockDefault getBanner() {
        return new SchematicBlockDefault() {
            @Nonnull
            @Override
            public List<ItemStack> computeRequiredItems() {
                // The base colour is now baked into the block itself (one BannerBlock per DyeColor,
                // like wool/concrete) rather than packed into NBT, so the block alone gives the
                // correctly-coloured banner item. Only the pattern layers still need decoding from NBT.
                ItemStack stack = new ItemStack(blockState.getBlock());
                if (tileNbt != null && tileNbt.contains("patterns")) {
                    BannerPatternLayers patterns = BannerPatternLayers.CODEC
                        .parse(NbtOps.INSTANCE, tileNbt.get("patterns"))
                        .result()
                        .orElse(BannerPatternLayers.EMPTY);
                    stack.set(DataComponents.BANNER_PATTERNS, patterns);
                }
                return Collections.singletonList(stack);
            }
        };
    }

    private static SchematicBlockDefault getVine() {
        return new SchematicBlockDefault() {
            @Override
            public boolean isReadyToBuild(Level world, BlockPos blockPos) {
                return super.isReadyToBuild(world, blockPos)
                    && (world.getBlockState(blockPos.above()).getBlock() instanceof VineBlock
                        || StreamSupport.stream(Direction.Plane.HORIZONTAL.spliterator(), false)
                            .map(blockPos::relative)
                            .anyMatch(neighborPos -> {
                                BlockState neighborState = world.getBlockState(neighborPos);
                                return neighborState.isCollisionShapeFullBlock(world, neighborPos)
                                    && neighborState.blocksMotion();
                            }));
            }
        };
    }
}
