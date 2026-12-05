package com.vexelskies_mod;

import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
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
    private final List<BlockPos> offsetsYard = new ArrayList<>();
    private BlockPos yardOrigin = BlockPos.ZERO;
    private DroidPhysX motorLocal;
    private DroidPhysX.CorpoRigido corpoFisico;
    private double pisoAtualY = 0;

    public VexelBodyEntity(EntityType<?> type, Level level) { super(type, level); this.blocksBuilding = true; this.setNoGravity(true); }
    @Override protected void defineSynchedData() { this.entityData.define(ROT_Z, 0.0f); this.entityData.define(TIPO_CORPO, 0); this.entityData.define(BLOCOS_SYNC, new CompoundTag()); }

    private void lerDoShipyard() {
        if (level.isClientSide || !yardOrigin.equals(BlockPos.ZERO)) {
            blocosLocais.clear();
            for (BlockPos off : offsetsYard) {
                BlockState st = level.getBlockState(yardOrigin.offset(off));
                if (!st.isAir()) blocosLocais.add(new BlocoLocal(off.getX(), off.getY(), off.getZ(), st));
            }
            sincronizar();
        }
    }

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
            for (int i = 0; i  getBlocosLocais() { return blocosLocais; }
    public VoxelShape getFormaVoxels() {
        VoxelShape forma = Shapes.empty();
        for (BlocoLocal b : blocosLocais) forma = Shapes.or(forma, Shapes.box(b.dx, b.dy, b.dz, b.dx + 1.0, b.dy + 1.0, b.dz + 1.0));
        return forma.isEmpty() ? Shapes.block() : forma;
    }

    private void atualizarCaixa() { setBoundingBox(getFormaVoxels().bounds().move(getX() - 0.5, getY() - 0.5, getZ() - 0.5)); }
    private void iniciarMotor(double basePisoY) {
        this.pisoAtualY = basePisoY; this.motorLocal = new DroidPhysX();
        this.corpoFisico = new DroidPhysX.CorpoRigido("CorpoMC", getX(), getY() - basePisoY, getZ(), 1.0, 1.0, 1.0, 0.16, 0.25, false);
        for (BlocoLocal b : blocosLocais) corpoFisico.addBloco(b.dx, b.dy, b.dz, 1.0, 10);
        motorLocal.addCorpo(corpoFisico); lerDoShipyard(); atualizarCaixa();
    }
    @Override public void tick() {
        super.tick();
        if (!level.isClientSide && motorLocal != null && corpoFisico != null) {
            boolean temChao = false; double chaoY = -9999;
            for (BlocoLocal b : blocosLocais) {
                BlockPos abaixo = new BlockPos(getX() + b.dx, getY() + b.dy - 0.55, getZ() + b.dz);
                if (!level.getBlockState(abaixo).getCollisionShape(level, abaixo).isEmpty()) {
                    temChao = true; chaoY = Math.max(chaoY, abaixo.getY() + 1.0 - b.dy);
                }
            }
            if (temChao) {
                this.pisoAtualY = chaoY;
                if (corpoFisico.pos.y  0) { player.setPos(player.getX(), bBox.maxY, player.getZ()); player.setOnGround(true); player.fallDistance = 0; }
                        else { player.setPos(player.getX(), bBox.minY - player.getBbHeight(), player.getZ()); }
                    } else if (ox < oz) {
                        player.setPos(player.getX() + (dx > 0 ? ox : -ox), player.getY(), player.getZ());
                    } else {
                        player.setPos(player.getX(), player.getY(), player.getZ() + (dz > 0 ? oz : -oz));
                    }
                    pBox = player.getBoundingBox();
                }
            }
        }
    }

    @Override public boolean isPickable() { return true; }
    @Override public boolean canBeCollidedWith() { return false; }
    @Override public boolean isPushable() { return false; }

    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (String.valueOf(stack.getItem().getRegistryName()).contains("disassembl")) {
            if (!level.isClientSide) desmontarParaMundo();
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.getItem() instanceof BlockItem blockItem) {
            if (!level.isClientSide) {
                Vec3 olho = player.getEyePosition();
                Vec3 fim = olho.add(player.getLookAngle().scale(6.0));
                BlocoLocal alvo = null; Direction face = null; double menor = Double.MAX_VALUE;
                for (BlocoLocal b : blocosLocais) {
                    AABB bBox = new AABB(getX() + b.dx - 0.5, getY() + b.dy - 0.5, getZ() + b.dz - 0.5,
                                         getX() + b.dx + 0.5, getY() + b.dy + 0.5, getZ() + b.dz + 0.5);
                    Optional<Vec3> hit = bBox.clip(olho, fim);
                    if (hit.isPresent() && olho.distanceToSqr(hit.get()) < menor) {
                        menor = olho.distanceToSqr(hit.get()); alvo = b; Vec3 p = hit.get();
                        double dx = p.x - bBox.getCenter().x, dy = p.y - bBox.getCenter().y, dz = p.z - bBox.getCenter().z;
                        if (Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > Math.abs(dz)) face = dx > 0 ? Direction.EAST : Direction.WEST;
                        else if (Math.abs(dy) > Math.abs(dz)) face = dy > 0 ? Direction.UP : Direction.DOWN;
                        else face = dz > 0 ? Direction.SOUTH : Direction.NORTH;
                    }
                }
                if (alvo != null && face != null) {
                    int nx = alvo.dx + face.getStepX(), ny = alvo.dy + face.getStepY(), nz = alvo.dz + face.getStepZ();
                    boolean ocupado = false;
                    for (BlockPos off : offsetsYard) if (off.getX() == nx && off.getY() == ny && off.getZ() == nz) ocupado = true;
                    if (!ocupado) {
                        BlockPos novoOff = new BlockPos(nx, ny, nz); offsetsYard.add(novoOff);
                        if (corpoFisico != null) corpoFisico.addBloco(nx, ny, nz, 1.0, 10);
                        if (!yardOrigin.equals(BlockPos.ZERO)) level.setBlock(yardOrigin.offset(novoOff), blockItem.getBlock().defaultBlockState(), 3);
                        lerDoShipyard(); atualizarCaixa();
                    }
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (!level.isClientSide) {
            level.playSound(null, blockPosition(), SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1.0f, 1.0f);
            if (level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS))
                for (BlocoLocal b : blocosLocais) Block.dropResources(b.state, level, blockPosition());
            if (level instanceof ServerLevel sl && !yardOrigin.equals(BlockPos.ZERO))
                for (BlockPos off : offsetsYard) sl.setBlock(yardOrigin.offset(off), Blocks.AIR.defaultBlockState(), 3);
            this.discard();
        }
        return true;
    }

    public void desmontarParaMundo() {
        if (level.isClientSide) return;
        if (level instanceof ServerLevel sl && !yardOrigin.equals(BlockPos.ZERO)) VexelShipyard.devolverParaMundo(sl, yardOrigin, offsetsYard, blockPosition());
        this.discard();
    }

    public static boolean ehBlocoProibido(Block b) { return b == Blocks.BEDROCK || b == Blocks.WATER || b == Blocks.LAVA; }
    public static void criarEstrutura(Level level, BlockPos origem, List<BlockPos> lista) {
        VexelBodyEntity ent = new VexelBodyEntity(VexelSkiesMod.VEXEL_BODY.get(), level); ent.setPos(origem.getX() + 0.5, origem.getY() + 0.5, origem.getZ() + 0.5);
        if (level instanceof ServerLevel sl) {
            ent.yardOrigin = VexelShipyard.alocarLote(sl);
            ent.offsetsYard.addAll(VexelShipyard.moverParaShipyard(sl, origem, lista, ent.yardOrigin));
            ent.lerDoShipyard();
        }
        ent.iniciarMotor(origem.getY()); level.addFreshEntity(ent);
    }

    public static void criarBlocoUnico(Level level, BlockPos pos) { criarEstrutura(level, pos, Collections.singletonList(pos)); }
    public static void criarCorpoFisico(Level level, BlockPos pos) {
        VexelBodyEntity ent = new VexelBodyEntity(VexelSkiesMod.VEXEL_BODY.get(), level); ent.entityData.set(TIPO_CORPO, 1);
        ent.setPos(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5); ent.blocosLocais.add(new BlocoLocal(0, 0, 0, Blocks.OAK_PLANKS.defaultBlockState()));
        ent.iniciarMotor(pos.getY()); level.addFreshEntity(ent);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        yardOrigin = NbtUtils.readBlockPos(tag.getCompound("YardOrigin"));
        ListTag list = tag.getList("Offsets", 10); offsetsYard.clear();
        for (int i = 0; i < list.size(); i++) offsetsYard.add(NbtUtils.readBlockPos(list.getCompound(i)));
        lerDoShipyard(); iniciarMotor(getY() - 0.5);
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("YardOrigin", NbtUtils.writeBlockPos(yardOrigin));
        ListTag list = new ListTag(); for (BlockPos off : offsetsYard) list.add(NbtUtils.writeBlockPos(off));
        tag.put("Offsets", list);
    }

    @Override public Packet<?> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
}
