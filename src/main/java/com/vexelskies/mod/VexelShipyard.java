package com.vexelskies.mod;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.world.ForgeChunkManager;
import java.util.*;

public class VexelShipyard {
    public static final int BASE_X = 25000000;
    public static final int ESPACAMENTO = 256;
    private static final Random RNG = new Random();

    public static BlockPos alocarLote(ServerLevel level) {
        int id = 1 + RNG.nextInt(15000);
        BlockPos origemYard = new BlockPos(BASE_X + (id * ESPACAMENTO), 100, 0);
        ChunkPos cp = new ChunkPos(origemYard);
        ForgeChunkManager.forceChunk(level, "vexelskies", origemYard, cp.x, cp.z, true, true);
        return origemYard;
    }

    public static List<BlockPos> moverParaShipyard(ServerLevel level, BlockPos origemMundo, List<BlockPos> blocosMundo, BlockPos origemYard) {
        List<BlockPos> locais = new ArrayList<>();
        for (BlockPos p : blocosMundo) {
            BlockState st = level.getBlockState(p);
            if (st.isAir() || VexelBodyEntity.ehBlocoProibido(st.getBlock())) continue;
            int dx = p.getX() - origemMundo.getX();
            int dy = p.getY() - origemMundo.getY();
            int dz = p.getZ() - origemMundo.getZ();
            BlockPos destinoYard = origemYard.offset(dx, dy, dz);
            level.setBlock(destinoYard, st, 3);
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            locais.add(new BlockPos(dx, dy, dz));
        }
        return locais;
    }

    public static void devolverParaMundo(ServerLevel level, BlockPos origemYard, List<BlockPos> offsets, BlockPos destinoMundo) {
        for (BlockPos off : offsets) {
            BlockPos posYard = origemYard.offset(off);
            BlockState st = level.getBlockState(posYard);
            if (!st.isAir()) {
                BlockPos alvo = destinoMundo.offset(off);
                if (level.getBlockState(alvo).isAir()) level.setBlock(alvo, st, 3);
                level.setBlock(posYard, Blocks.AIR.defaultBlockState(), 3);
            }
        }
        ChunkPos cp = new ChunkPos(origemYard);
        ForgeChunkManager.forceChunk(level, "vexelskies", origemYard, cp.x, cp.z, false, true);
    }
}
