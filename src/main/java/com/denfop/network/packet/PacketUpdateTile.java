package com.denfop.network.packet;

import com.denfop.IUCore;
import com.denfop.IUItem;
import com.denfop.blocks.TileBlockCreator;
import com.denfop.network.DecoderHandler;
import com.denfop.tiles.base.TileEntityBlock;
import com.denfop.utils.IUDiagnostics;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import java.io.IOException;

public class PacketUpdateTile implements IPacket {

    public PacketUpdateTile() {

    }

    public PacketUpdateTile(TileEntityBlock te) {
        final Chunk chunk = te.getWorld().getChunkFromBlockCoords(te.getPos());
        ExtendedBlockStorage extendedblockstorage = chunk.storageArrays[te.getPos().getY() >> 4];
        int i = te.getPos().getX() & 15;
        int j = te.getPos().getY();
        int k = te.getPos().getZ() & 15;
        extendedblockstorage.set(i, j & 15, k, te.getBlockState());
        IUCore.network.getServer().addTileToUpdate(te);

    }

    public PacketUpdateTile(CustomPacketBuffer data, EntityPlayerMP player) {

        IUCore.network.getServer().sendPacket(data, player);
    }

    private static void apply(BlockPos pos, Class<? extends TileEntityBlock> teClass, World world, byte[] is) {
        if (world.isBlockLoaded(pos, false)) {
            TileEntity te = world.getTileEntity(pos);
            if (teClass != null && (te == null || te.getClass() != teClass || te.isInvalid() || te.getWorld() != world)) {


                te = TileEntityBlock.instantiate(teClass);
                world.setTileEntity(pos, te);

                assert !te.isInvalid();

                assert te.getWorld() == world;
            } else {
                if (te == null) {
                    return;
                }

                new PacketUpdateTe(world, pos);
                if (te.isInvalid() || te.getWorld() != world) {
                    return;
                }


            }
            final CustomPacketBuffer buf = new CustomPacketBuffer();
            buf.writeBytes(is);
            ((TileEntityBlock) te).readPacket(buf);
            diagnoseApply(world, pos, (TileEntityBlock) te);
        }
    }

    /**
     * DIAGNOSTIC: on the client the tile entity is created/updated here, but this packet does not carry the block
     * state. If the client chunk is still holding the industrialupgrade:te placeholder afterwards, the position is
     * rendered from a state nobody baked a model for until the server sends a block update.
     */
    private static void diagnoseApply(World world, BlockPos pos, TileEntityBlock te) {
        if (!IUDiagnostics.enabled()) {
            return;
        }
        try {
            final IBlockState worldState = world.getBlockState(pos);
            final IBlockState teState = te.getBlockState();
            IUDiagnostics.logOnce("apply:" + pos + ":" + IUDiagnostics.side(world),
                    "PacketUpdateTile.apply"
                            + " | pos=" + pos
                            + " | side=" + IUDiagnostics.side(world)
                            + " | worldBlock=" + worldState.getBlock().getRegistryName()
                            + " | worldState=" + IUDiagnostics.props(worldState.getProperties())
                            + " | placeholder=" + (worldState.getBlock() == IUItem.invalid)
                            + " | te=" + te.getClass().getName()
                            + " | teState=" + (teState == null ? "null" : IUDiagnostics.props(teState.getProperties()))
                            + " | thread=" + IUDiagnostics.thread());
        } catch (RuntimeException e) {
            IUDiagnostics.log("PacketUpdateTile.apply diagnostic failed: " + e);
        }
    }

    @Override
    public byte getId() {
        return 0;
    }

    @Override
    public void readPacket(final CustomPacketBuffer is, final EntityPlayer entityPlayer) {
        final int dimensionId = is.readInt();
        BlockPos pos;
        try {
            pos = DecoderHandler.decode(is, BlockPos.class);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        int firstPart = is.readShort();
        int secondPart = is.readShort();
        Class<? extends TileEntityBlock> teClass = TileBlockCreator.instance.get(firstPart).teInfo
                .getListBlock()
                .get(secondPart)
                .getTeClass();
        byte[] bytes = new byte[is.writerIndex() - is.readerIndex()];
        is.readBytes(bytes);
        if (!(is.readerIndex() < is.writerIndex())) {
            IUCore.proxy.requestTick(false, () -> {
                World world = IUCore.proxy.getPlayerWorld();
                if (world != null && world.provider.getDimension() == dimensionId) {
                    apply(pos, teClass, world, bytes);

                }
            });
        }
    }

    @Override
    public EnumTypePacket getPacketType() {
        return EnumTypePacket.SERVER;
    }

}
