package com.vexelskies.mod;

import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.syncher.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.network.NetworkHooks;
import java.util.*;

public class VexelBodyEntity extends Entity {
    private static final EntityDataAccessor<Float> ROT_Z = SynchedEntityData.defineId(VexelBodyEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> TIPO_CORPO = SynchedEntityData.defineId(VexelBodyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> BLOCOS_SYNC = SynchedEntityData.defineId(VexelBodyEntity.class, EntityDataSerializers.COMPOUND_TAG);

    public static class BlocoLocal {
        public final int dx, dy, dz; public final BlockState state;
        public BlocoLocal(int dx, int dy, int dz, BlockState st) { this.dx = dx; this.dy = dy; this.dz = dz; this.state = st; }
    }

    private final List<BlocoLocal> blocosLocais = new ArrayList<>();
    private DroidPhysX motorLocal;
    private DroidPhysX.CorpoRigido corpoFisico;
    private double pisoAtualY = 0;

    public VexelBodyEntity(EntityType<?> type, Level level) { super(type, level); this.blocksBuilding = true; }
    @Override protected void defineSynchedData() { this.entityData.define(ROT_Z, 0.0f); this.entityData.define(TIPO_CORPO, 0); this.entityData.define(BLOCOS_SYNC, new CompoundTag()); }
    private void sincronizar() {
        if (!level.isClientSide) {
            CompoundTag tag = new CompoundTag(); ListTag list = new ListTag();
            for (BlocoLocal b : blocosLocais) {
                CompoundTag bt = new CompoundTag(); bt.putInt("dx", b.dx); bt.putInt("dy", b.dy); bt.putInt("dz", b.dz);
                bt.put("st", NbtUtils.writeBlockState(b.state)); list.add(bt);
            }
            tag.put("Blocos", list); this.entityData.set(BLOCOS_SYNC, tag);
        }
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (BLOCOS_SYNC.equals(key) && level.isClientSide) {
            ListTag list = this.entityData.get(BLOCOS_SYNC).getList("Blocos", 10); blocosLocais.clear();
            for (int i = 0; i != list.size(); i++) {
                CompoundTag bt = list.getCompound(i);
                blocosLocais.add(new BlocoLocal(bt.getInt("dx"), bt.getInt("dy"), bt.getInt("dz"), NbtUtils.readBlockState(bt.getCompound("st"))));
            }
            atualizarCaixa();
        }
    }
    public float getRotZ() { return this.entityData.get(ROT_Z); }
    public int getTipoCorpo() { return this.entityData.get(TIPO_CORPO); }
    public int getQuantidadeBlocos() { return blocosLocais.size(); }
    public List<BlocoLocal> getBlocosLocais() { return blocosLocais; }
    private void atualizarCaixa() {
        double minX = 0, minY = 0, minZ = 0, maxX = 0, maxY = 0, maxZ = 0;
        for (BlocoLocal b : blocosLocais) {
            minX = Math.min(minX, b.dx); minY = Math.min(minY, b.dy); minZ = Math.min(minZ, b.dz);
            maxX = Math.max(maxX, b.dx); maxY = Math.max(maxY, b.dy); maxZ = Math.max(maxZ, b.dz);
        }
        setBoundingBox(new AABB(getX() + minX - 0.5, getY() + minY - 0.5, getZ() + minZ - 0.5, getX() + maxX + 0.5, getY() + maxY + 0.5, getZ() + maxZ + 0.5));
    }
    private void iniciarMotor(double basePisoY) {
        this.pisoAtualY = basePisoY; this.motorLocal = new DroidPhysX();
        this.corpoFisico = new DroidPhysX.CorpoRigido("CorpoMC", getX(), getY() - basePisoY, getZ(), 1.0, 1.0, 1.0, 0.16, 0.72, false);
        for (BlocoLocal b : blocosLocais) corpoFisico.addBloco(b.dx, b.dy, b.dz, 1.8, 10);
        motorLocal.addCorpo(corpoFisico); sincronizar(); atualizarCaixa();
    }
    @Override public void tick() {
        super.tick();
        if (!level.isClientSide && motorLocal != null && corpoFisico != null) {
            double minY = 0;
            for (BlocoLocal b : blocosLocais) if (b.dy < minY) minY = b.dy;
            BlockPos abaixo = new BlockPos(getX(), getY() + minY - 0.55, getZ());
            if (!level.getBlockState(abaixo).isAir()) {
                pisoAtualY = abaixo.getY() + 1.0 - minY;
                if (corpoFisico.pos.y <= 0.52 && corpoFisico.vel.y < 0) { corpoFisico.pos.y = 0.5; corpoFisico.vel.y = 0; }
            } else {
                pisoAtualY -= 0.25;
                corpoFisico.pos.y += 0.25;
            }
            motorLocal.atualizar(0.05);
            setPos(corpoFisico.pos.x, pisoAtualY + corpoFisico.pos.y, corpoFisico.pos.z);
            this.entityData.set(ROT_Z, (float) corpoFisico.ori.grausZ());
        }
        atualizarCaixa();
    }
    @Override public boolean isPickable() { return true; }
    @Override public boolean canBeCollidedWith() { return true; }
    @Override public boolean isPushable() { return true; }
    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getItem() == VexelSkiesMod.DISASSEMBLER_STICK.get() || stack.getItem() == VexelSkiesMod.SHIP_DISASSEMBLER.get().asItem()) {
            if (!level.isClientSide) desmontarParaMundo();
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.getItem() instanceof BlockItem blockItem) {
            if (!level.isClientSide) {
                Direction dir = Direction.orderedByNearest(player)[0].getOpposite();
                int nx = dir.getStepX(), ny = dir.getStepY(), nz = dir.getStepZ();
                for (int k = 0; k != blocosLocais.size(); k++) { BlocoLocal b = blocosLocais.get(k); if (b.dx == nx && b.dy == ny && b.dz == nz) { nx += dir.getStepX(); ny += dir.getStepY(); nz += dir.getStepZ(); k = -1; } }
                blocosLocais.add(new BlocoLocal(nx, ny, nz, blockItem.getBlock().defaultBlockState()));
                if (corpoFisico != null) corpoFisico.addBloco(nx, ny, nz, 1.8, 10);
                if (!player.getAbilities().instabuild) stack.shrink(1);
                level.playSound(null, blockPosition(), SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0f, 1.0f);
                sincronizar(); atualizarCaixa();
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (!level.isClientSide) {
            level.playSound(null, blockPosition(), SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1.0f, 1.0f);
            if (source.getEntity() instanceof Player p && !p.getAbilities().instabuild)
                for (BlocoLocal b : blocosLocais) Block.dropResources(b.state, level, blockPosition());
            this.discard();
        }
        return true;
    }
    public void desmontarParaMundo() {
        if (level.isClientSide) return;
        BlockPos base = blockPosition();
        for (BlocoLocal b : blocosLocais) { BlockPos alvo = base.offset(b.dx, b.dy, b.dz); if (level.getBlockState(alvo).isAir()) level.setBlock(alvo, b.state, 3); }
        this.discard();
    }
    public static boolean ehBlocoProibido(Block b) { return b == Blocks.BEDROCK || b == Blocks.WATER || b == Blocks.LAVA; }
    public static void criarEstrutura(Level level, BlockPos origem, List<BlockPos> lista) {
        VexelBodyEntity ent = new VexelBodyEntity(VexelSkiesMod.VEXEL_BODY.get(), level); ent.setPos(origem.getX() + 0.5, origem.getY() + 0.5, origem.getZ() + 0.5);
        int count = 0;
        for (BlockPos p : lista) {
            if (count++ >= 256) break; BlockState st = level.getBlockState(p);
            if (st.isAir() || ehBlocoProibido(st.getBlock())) continue;
            ent.blocosLocais.add(new BlocoLocal(p.getX() - origem.getX(), p.getY() - origem.getY(), p.getZ() - origem.getZ(), st));
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        ent.iniciarMotor(origem.getY()); level.addFreshEntity(ent);
    }
    public static void criarBlocoUnico(Level level, BlockPos pos) {
        BlockState st = level.getBlockState(pos); if (st.isAir() || !(st.getDestroySpeed(level, pos) >= 0)) return;
        VexelBodyEntity ent = new VexelBodyEntity(VexelSkiesMod.VEXEL_BODY.get(), level); ent.setPos(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        ent.blocosLocais.add(new BlocoLocal(0, 0, 0, st)); level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        ent.iniciarMotor(pos.getY()); level.addFreshEntity(ent);
    }
    public static void criarEsferaMadeira(Level level, BlockPos pos) {
        VexelBodyEntity ent = new VexelBodyEntity(VexelSkiesMod.VEXEL_BODY.get(), level); ent.entityData.set(TIPO_CORPO, 1);
        ent.setPos(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5); ent.blocosLocais.add(new BlocoLocal(0, 0, 0, Blocks.OAK_PLANKS.defaultBlockState()));
        ent.iniciarMotor(pos.getY()); level.addFreshEntity(ent);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        ListTag list = tag.getList("Blocos", 10); blocosLocais.clear();
        for (int i = 0; i < list.size(); i++) { CompoundTag bt = list.getCompound(i); blocosLocais.add(new BlocoLocal(bt.getInt("dx"), bt.getInt("dy"), bt.getInt("dz"), NbtUtils.readBlockState(bt.getCompound("st")))); }
        iniciarMotor(getY() - 0.5);
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        ListTag list = new ListTag();
        for (BlocoLocal b : blocosLocais) { CompoundTag bt = new CompoundTag(); bt.putInt("dx", b.dx); bt.putInt("dy", b.dy); bt.putInt("dz", b.dz); bt.put("st", NbtUtils.writeBlockState(b.state)); list.add(bt); }
        tag.put("Blocos", list);
    }
    @Override public Packet<?> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
}
