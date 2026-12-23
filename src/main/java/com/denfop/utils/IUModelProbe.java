package com.denfop.utils;

import com.denfop.IUItem;
import com.denfop.blocks.BlockTileEntity;
import com.denfop.tiles.base.TileEntityBlock;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockModelShapes;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-only diagnostics for the "machine renders as the purple missing-model cube" investigation.
 * <p>
 * This is the stage that the earlier probes could not see: the block state may be perfectly valid and the tile
 * entity healthy, yet the renderer still draws {@code ModelManager.getMissingModel()} because the state was never
 * baked into {@code BlockModelShapes.bakedModelStore} (an identity map), or because the baked model ended up with
 * missing textures.
 * <p>
 * Called from {@code BlockTileEntity.getActualState} - exactly the state the chunk mesher renders with. All work is
 * wrapped in a try/catch, logging can be disabled with {@code -Diu.diag.model=false}.
 */
public final class IUModelProbe {

    private static final boolean ENABLED = Boolean.parseBoolean(System.getProperty("iu.diag.model", "true"));
    /**
     * States whose model scan was already reported. Checked before building any log string, because this probe
     * runs for every IU block of every chunk rebuild.
     */
    private static final Set<IBlockState> SCANNED = Collections.newSetFromMap(new ConcurrentHashMap<>());
    /**
     * Re-entry guard. It must be per thread: chunk sections are meshed by many "Chunk Batcher" threads at once,
     * and a single shared flag made every other thread silently skip its probe exactly when it mattered most
     * (the burst of meshing right after a chunk is loaded).
     */
    private static final ThreadLocal<Boolean> BUSY = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private IUModelProbe() {
    }

    public static void probe(
            IBlockState rawState,
            IBlockState actualState,
            IBlockAccess world,
            BlockPos pos,
            TileEntity tile
    ) {
        if (!ENABLED || !IUDiagnostics.enabled() || BUSY.get() || actualState == null) {
            return;
        }
        // Never touch the client renderer from a real (integrated or dedicated) server world.
        if (world instanceof World && !((World) world).isRemote) {
            return;
        }
        BUSY.set(Boolean.TRUE);
        try {
            final Minecraft mc = Minecraft.getMinecraft();
            if (mc == null || mc.getBlockRendererDispatcher() == null) {
                return;
            }
            final BlockModelShapes shapes = mc.getBlockRendererDispatcher().getBlockModelShapes();
            if (shapes == null || shapes.getModelManager() == null) {
                return;
            }
            final IBakedModel missingModel = shapes.getModelManager().getMissingModel();
            final IBakedModel model = shapes.getModelForState(actualState);
            final TextureAtlasSprite missingSprite =
                    mc.getTextureMapBlocks() == null ? null : mc.getTextureMapBlocks().getMissingSprite();

            final boolean modelMissing = model == null || model == missingModel;
            // Note: AbstractModel#getParticleTexture() returns the missing sprite by design (cables, pipes, ...),
            // so the particle texture alone is not a purple signal - only quads using the missing sprite are.
            final TextureAtlasSprite particle = modelMissing ? null : model.getParticleTexture();

            final String blockName = registry(actualState.getBlock());
            final String rawName = rawState == null ? "null" : registry(rawState.getBlock());
            final boolean placeholder =
                    rawState != null && IUItem.invalid != null && rawState.getBlock() == IUItem.invalid;
            final boolean stateIsTeInstance =
                    !(tile instanceof TileEntityBlock) || ((TileEntityBlock) tile).blockState == actualState;

            // Building the property dump is expensive and this method runs for every IU block of every chunk
            // rebuild, so only build the detail string when something is actually going to be logged.
            final String missingKey = modelMissing ? "model-missing:" + pos + ":" + blockName : null;
            final boolean log = modelMissing ? !IUDiagnostics.alreadyReported(missingKey) : SCANNED.add(actualState);
            if (log) {
                final String detail = " | pos=" + pos
                        + " | raw=" + rawName + (rawState == null ? "" : IUDiagnostics.props(rawState.getProperties()))
                        + " | actual=" + blockName + IUDiagnostics.props(actualState.getProperties())
                        + " | te=" + (tile == null ? "null" : tile.getClass().getName())
                        + (tile instanceof TileEntityBlock ? " | teActive='" + ((TileEntityBlock) tile).active + "'" : "")
                        + " | teStateIsModelState=" + stateIsTeInstance
                        + " | modelMissing=" + modelMissing
                        + " | particle=" + icon(particle)
                        + " | placeholderBlock=" + placeholder
                        + " | side=" + IUDiagnostics.side(world)
                        + " | thread=" + IUDiagnostics.thread();

                if (modelMissing) {
                    final IBlockState extended = extendedState(actualState, world, pos);
                    final int[] scan = scanQuads(model, actualState, missingSprite);
                    IUDiagnostics.logOnce(missingKey,
                            "PURPLE: state resolves to the missing model" + detail
                                    + " | quads=" + scan[0] + " missingQuads=" + scan[1]
                                    + " | extendedDiffers=" + (extended != null && extended != actualState));
                } else {
                    // Vanilla renderBlock looks the model up with the actual state and only afterwards applies
                    // getExtendedState(); custom models (e.g. ModelCable) then pick quads from that extended
                    // state. Probe both, so a model that yields no quads for the extended state is not mistaken
                    // for a healthy one.
                    final IBlockState extended = extendedState(actualState, world, pos);
                    final boolean extendedDiffers = extended != null && extended != actualState;
                    final int[] scan = scanQuads(model, actualState, missingSprite);
                    final int[] renderedScan = extendedDiffers ? scanQuads(model, extended, missingSprite) : scan;
                    final boolean purple = renderedScan[0] == 0 || renderedScan[1] > 0;
                    IUDiagnostics.logOnce("model-scan:" + blockName + ":" + typeKey(actualState),
                            (purple ? "PURPLE: model exists but the rendered state has no usable quads" : "model scan OK")
                                    + detail
                                    + " | quads=" + scan[0] + " missingQuads=" + scan[1]
                                    + " | extendedDiffers=" + extendedDiffers
                                    + " | renderedQuads=" + renderedScan[0]
                                    + " renderedMissingQuads=" + renderedScan[1]);
                }
            }

            if (placeholder) {
                // The placement helper writes industrialupgrade:te into the world first and only then fixes the
                // chunk data. If the client chunk still holds that state long after placement, the renderer is
                // looking at a state the player never meant to have here.
                IUDiagnostics.logOnce("placeholder:" + pos,
                        "WORLD BLOCK IS STILL THE PLACEMENT PLACEHOLDER"
                                + " | pos=" + pos
                                + " | raw=" + IUDiagnostics.props(rawState.getProperties())
                                + " | te=" + (tile == null ? "null" : tile.getClass().getName())
                                + " | side=" + IUDiagnostics.side(world)
                                + " | thread=" + IUDiagnostics.thread());
            }
        } catch (Throwable t) {
            IUDiagnostics.logOnce("model-probe-error:" + t.getClass().getName(),
                    "IUModelProbe failed: " + IUDiagnostics.stack(t, 8));
        } finally {
            BUSY.set(Boolean.FALSE);
        }
    }

    /**
     * Machine type only (no facing), so the one-time model scan is not repeated for every facing variant.
     */
    private static String typeKey(IBlockState state) {
        if (state.getBlock() instanceof BlockTileEntity) {
            try {
                final BlockTileEntity block = (BlockTileEntity) state.getBlock();
                return block.getTypeProperty().getName(state.getValue(block.getTypeProperty()));
            } catch (RuntimeException ignored) {
                // fall through to the full property dump
            }
        }
        return IUDiagnostics.props(state.getProperties());
    }

    private static IBlockState extendedState(IBlockState state, IBlockAccess world, BlockPos pos) {
        try {
            return state.getBlock().getExtendedState(state, world, pos);
        } catch (Throwable t) {
            return null;
        }
    }

    private static int[] scanQuads(IBakedModel model, IBlockState state, TextureAtlasSprite missingSprite) {
        int total = 0;
        int missing = 0;
        if (model == null) {
            return new int[]{0, 0};
        }
        final List<BakedQuad> general = model.getQuads(state, null, 0L);
        total += general.size();
        for (BakedQuad quad : general) {
            if (isMissing(quad, missingSprite)) {
                missing++;
            }
        }
        for (EnumFacing facing : EnumFacing.values()) {
            final List<BakedQuad> quads = model.getQuads(state, facing, 0L);
            total += quads.size();
            for (BakedQuad quad : quads) {
                if (isMissing(quad, missingSprite)) {
                    missing++;
                }
            }
        }
        return new int[]{total, missing};
    }

    private static boolean isMissing(BakedQuad quad, TextureAtlasSprite missingSprite) {
        return quad != null && (quad.getSprite() == null || quad.getSprite() == missingSprite);
    }

    private static String icon(TextureAtlasSprite sprite) {
        return sprite == null ? "null" : sprite.getIconName();
    }

    private static String registry(Block block) {
        if (block == null) {
            return "null";
        }
        return block.getRegistryName() == null ? String.valueOf(block) : block.getRegistryName().toString();
    }

}
