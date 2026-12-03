package com.vexelskies.mod;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.syncher.*;
import net.minecraft.sounds.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import java.util.*;

public class VexelBodyEntity extends Entity {
    private static final EntityDataAccessor<Float> ROT_Z = SynchedEntityData.defineId(VexelBodyEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> TIPO_CORPO = SynchedEntityData.defineId(VexelBodyEntity.class, EntityDataSerializers.INT);

    public static class BlocoLocal {
        public final int dx, dy, dz;
        public final BlockState state;
        public BlocoLocal(int dx, int dy, int dz, BlockState st) { this.dx = dx; this.dy = dy; this.dz = dz; this.state = st; }
    }

    private final List<BlocoLocal> blocosLocais = new ArrayList<>();
    private DroidPhysX motorLocal;
    private DroidPhysX.CorpoRigido corpoFisico;
    private double pisoAtualY = 0;

    public VexelBodyEntity(EntityType<?> type, Level level) { super(type, level); this.blocksBuilding = true; }
    @Override protected void defineSynchedData() { this.entityData.define(ROT_Z, 0.0f); this.entityData.define(TIPO_CORPO, 0); }
    public float getRotZ() { return this.entityData.get(ROT_Z); }
    public int getTipoCorpo() { return this.entityData.get(TIPO_CORPO); }
    public int getQuantidadeBlocos() { return blocosLocais.size(); }
    public List<BlocoLocal> getBlocosLocais() { return blocosLocais; }
    private void iniciarMotor(double basePisoY) {
        this.pisoAtualY = basePisoY;
        this.motorLocal = new DroidPhysX();
        this.corpoFisico = new DroidPhysX.CorpoRigido("CorpoMC", getX(), getY() - basePisoY, getZ(), 1.0, 1.0, 1.0, 0.16, 0.72, false);
        for (BlocoLocal b : blocosLocais) corpoFisico.addBloco(b.dx, b.dy, b.dz, 1.8, 10);
        motorLocal.addCorpo(corpoFisico);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level.isClientSide && motorLocal != null && corpoFisico != null) {
            BlockPos abaixo = new BlockPos(getX(), getY() - 0.55, getZ());
            if (!level.getBlockState(abaixo).isAir()) {
                double novoPiso = abaixo.getY() + 1.0;
                corpoFisico.pos.y += (pisoAtualY - novoPiso);
                pisoAtualY = novoPiso;
            } else {
                pisoAtualY -= 2.0;
                corpoFisico.pos.y += 2.0;
            }
            motorLocal.atualizar(0.05);
            setPos(corpoFisico.pos.x, pisoAtualY + corpoFisico.pos.y, corpoFisico.pos.z);
            this.entityData.set(ROT_Z, (float) corpoFisico.ori.grausZ());
        }
    }

    @Override public boolean isPickable() { return true; }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level.isClientSide) {
            if (getTipoCorpo() == 1) {
                level.playSound(null, blockPosition(), SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1.0f, 1.0f);
                this.discard();
                return true;
            } else if (corpoFisico != null && source.getEntity() != null) {
                Vec3 dir = source.getEntity().getLookAngle();
                corpoFisico.vel.x += dir.x * 6.5; corpoFisico.vel.y += 3.0; corpoFisico.velAng.z += (dir.x >= 0 ? -3.0 : 3.0);
            }
        }
        return true;
    }
    public void desmontarParaMundo() {
        if (level.isClientSide) return;
        BlockPos base = blockPosition();
        for (BlocoLocal b : blocosLocais) {
            BlockPos alvo = base.offset(b.dx, b.dy, b.dz);
            if (level.getBlockState(alvo).isAir()) level.setBlock(alvo, b.state, 3);
        }
        this.discard();
    }

    public static void criarEstrutura(Level level, BlockPos origem, List<BlockPos> lista) {
        VexelBodyEntity ent = new VexelBodyEntity(VexelSkiesMod.VEXEL_BODY.get(), level);
        ent.setPos(origem.getX() + 0.5, origem.getY() + 0.5, origem.getZ() + 0.5);
        for (BlockPos p : lista) {
            BlockState st = level.getBlockState(p);
            if (st.getBlock() == VexelSkiesMod.SHIP_ASSEMBLER.get()) st = Blocks.IRON_BLOCK.defaultBlockState();
            ent.blocosLocais.add(new BlocoLocal(p.getX() - origem.getX(), p.getY() - origem.getY(), p.getZ() - origem.getZ(), st));
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        ent.iniciarMotor(origem.getY());
        level.addFreshEntity(ent);
    }

    public static void criarBlocoUnico(Level level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        if (st.isAir() || !(st.getDestroySpeed(level, pos) >= 0)) return;
        VexelBodyEntity ent = new VexelBodyEntity(VexelSkiesMod.VEXEL_BODY.get(), level);
        ent.setPos(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        ent.blocosLocais.add(new BlocoLocal(0, 0, 0, st));
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        ent.iniciarMotor(pos.getY());
        level.addFreshEntity(ent);
    }
    public static void criarEsferaMadeira(Level level, BlockPos pos) {
        VexelBodyEntity ent = new VexelBodyEntity(VexelSkiesMod.VEXEL_BODY.get(), level);
        ent.entityData.set(TIPO_CORPO, 1);
        ent.setPos(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        ent.blocosLocais.add(new BlocoLocal(0, 0, 0, Blocks.OAK_PLANKS.defaultBlockState()));
        ent.iniciarMotor(pos.getY());
        level.addFreshEntity(ent);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        ListTag list = tag.getList("Blocos", 10); blocosLocais.clear();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag bt = list.getCompound(i);
            blocosLocais.add(new BlocoLocal(bt.getInt("dx"), bt.getInt("dy"), bt.getInt("dz"), NbtUtils.readBlockState(bt.getCompound("st"))));
        }
        iniciarMotor(getY() - 0.5);
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        ListTag list = new ListTag();
        for (BlocoLocal b : blocosLocais) {
            CompoundTag bt = new CompoundTag();
            bt.putInt("dx", b.dx); bt.putInt("dy", b.dy); bt.putInt("dz", b.dz); bt.put("st", NbtUtils.writeBlockState(b.state));
            list.add(bt);
        }
        tag.put("Blocos", list);
    }
    @Override public Packet<?> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
}
