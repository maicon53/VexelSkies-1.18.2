package com.vexelskies.mod;
import net.minecraft.world.level.block.Blocks;
import java.util.*;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.world.item.context.UseOnContext;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Material;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import java.util.*;

@Mod("vexelskies")
public class VexelSkiesMod {
    public static final Map<UUID, BlockPos> P1 = new HashMap<>(), P2 = new HashMap<>();
    public static boolean cliqueArea(Player pl, Level lv, BlockPos pos) {
        UUID id = pl.getUUID();
        if (pl.isShiftKeyDown()) {
            if (!lv.isClientSide) { P1.put(id, pos.immutable()); P2.remove(id); pl.displayClientMessage(new TextComponent("§d[Vexel Skies] §fPonta 1 marcada: §a" + pos.toShortString()), true); }
            return true;
        }
        if (P1.containsKey(id) && !P2.containsKey(id)) {
            if (!lv.isClientSide) { P2.put(id, pos.immutable()); pl.displayClientMessage(new TextComponent("§d[Vexel Skies] §fPonta 2 marcada! Agora bote o Ship Assembler e clique nele!"), true); }
            return true;
        }
        return false;
    }
    public static boolean montarArea(Player pl, Level lv, BlockPos pos) {
        UUID id = pl.getUUID();
        if (!P1.containsKey(id) || !P2.containsKey(id)) return false;
        BlockPos a = P1.remove(id), b = P2.remove(id);
        List<BlockPos> l = new ArrayList<>();
        for (int x = Math.min(a.getX(), b.getX()); x <= Math.max(a.getX(), b.getX()); x++)
            for (int y = Math.min(a.getY(), b.getY()); y <= Math.max(a.getY(), b.getY()); y++)
                for (int z = Math.min(a.getZ(), b.getZ()); z <= Math.max(a.getZ(), b.getZ()); z++) {
                    BlockPos bp = new BlockPos(x, y, z);
                    if (!lv.getBlockState(bp).isAir() && !VexelBodyEntity.ehBlocoProibido(lv.getBlockState(bp).getBlock())) l.add(bp);
                }
        VexelBodyEntity.criarEstrutura(lv, pos, l);
        pl.displayClientMessage(new TextComponent("§d[Vexel Skies] §aÁrea ativada (" + l.size() + " blocos)!"), true);
        return true;
    }

    public static final String MODID = "vexelskies";
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITIES, MODID);

    public static final CreativeModeTab TAB = new CreativeModeTab("vexelskies") {
        @Override public ItemStack makeIcon() { return new ItemStack(GRAVETO_BOLA.get()); }
    };

    public static final RegistryObject<Block> SHIP_ASSEMBLER = BLOCKS.register("ship_assembler",
        () -> new ShipAssemblerBlock(BlockBehaviour.Properties.of(Material.METAL).strength(2.0f)));
    public static final RegistryObject<Item> SHIP_ASSEMBLER_ITEM = ITEMS.register("ship_assembler",
        () -> new BlockItem(SHIP_ASSEMBLER.get(), new Item.Properties().tab(TAB)) { @Override public InteractionResult useOn(UseOnContext c) { if (c.getPlayer() != null && VexelSkiesMod.cliqueArea(c.getPlayer(), c.getLevel(), c.getClickedPos())) return InteractionResult.sidedSuccess(c.getLevel().isClientSide); return super.useOn(c); } });

    public static final RegistryObject<Block> SHIP_DISASSEMBLER = BLOCKS.register("ship_disassembler",
        () -> new ShipDisassemblerBlock(BlockBehaviour.Properties.of(Material.METAL).strength(2.0f)));
    public static final RegistryObject<Item> SHIP_DISASSEMBLER_ITEM = ITEMS.register("ship_disassembler",
        () -> new BlockItem(SHIP_DISASSEMBLER.get(), new Item.Properties().tab(TAB)));

    public static final RegistryObject<Item> GRAVETO_BOLA = ITEMS.register("graveto_bola",
        () -> new GravetoEncantadoItem(new Item.Properties().tab(TAB).stacksTo(1), 1));
    public static final RegistryObject<Item> GRAVETO_BLOCO = ITEMS.register("graveto_bloco",
        () -> new GravetoEncantadoItem(new Item.Properties().tab(TAB).stacksTo(1), 2));
    public static final RegistryObject<Item> GRAVETO_DESMONTADOR = ITEMS.register("graveto_desmontador",
        () -> new GravetoEncantadoItem(new Item.Properties().tab(TAB).stacksTo(1), 3));

    public static final RegistryObject<EntityType<VexelBodyEntity>> VEXEL_BODY = ENTITIES.register("vexel_body",
        () -> EntityType.Builder.<VexelBodyEntity>of(VexelBodyEntity::new, MobCategory.MISC)
            .sized(1.0f, 1.0f).clientTrackingRange(64).updateInterval(1).build("vexel_body"));

    public VexelSkiesMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus); ITEMS.register(bus); ENTITIES.register(bus);
    }

    public static class ShipAssemblerBlock extends Block {
        public ShipAssemblerBlock(Properties p) { super(p); }
        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (!level.isClientSide && VexelSkiesMod.montarArea(player, level, pos)) return InteractionResult.CONSUME;
            if (!level.isClientSide) {
                List<BlockPos> encontrados = coletarConectados(level, pos, 64);
                if (encontrados.size() >= 2) {
                    VexelBodyEntity.criarEstrutura(level, pos, encontrados);
                    player.displayClientMessage(new TextComponent("§b[Vexel Skies] §fEstrutura montada com §e" + encontrados.size() + " blocos§f!"), true);
                } else {
                    player.displayClientMessage(new TextComponent("§cConecte pelo menos 2 blocos ao Ship Assembler!"), true);
                }
            }
            return InteractionResult.SUCCESS;
        }
        private List<BlockPos> coletarConectados(Level level, BlockPos inicio, int max) {
            List<BlockPos> res = new ArrayList<>(); Queue<BlockPos> fila = new LinkedList<>(); Set<BlockPos> vis = new HashSet<>();
            fila.add(inicio); vis.add(inicio);
            while (!fila.isEmpty() && res.size() < max) {
                BlockPos atual = fila.poll(); BlockState st = level.getBlockState(atual);
                if (!st.isAir() && st.getBlock() != Blocks.GRASS_BLOCK && st.getBlock() != Blocks.DIRT && st.getBlock() != Blocks.STONE && !VexelBodyEntity.ehBlocoProibido(st.getBlock()) && st.getDestroySpeed(level, atual) >= 0) {
                    res.add(atual);
                    for (BlockPos viz : new BlockPos[]{atual.above(), atual.below(), atual.north(), atual.south(), atual.east(), atual.west()}) {
                        if (!vis.contains(viz) && !level.getBlockState(viz).isAir()) { vis.add(viz); fila.add(viz); }
                    }
                }
            }
            return res;
        }
    }

    public static class ShipDisassemblerBlock extends Block {
        public ShipDisassemblerBlock(Properties p) { super(p); }
        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (!level.isClientSide) {
                List<VexelBodyEntity> perto = level.getEntitiesOfClass(VexelBodyEntity.class, new AABB(pos).inflate(6.0));
                int desmontados = 0;
                for (VexelBodyEntity ent : perto) {
                    if (ent.getQuantidadeBlocos() >= 2) { ent.desmontarParaMundo(); desmontados++; }
                }
                if (desmontados > 0) player.displayClientMessage(new TextComponent("§a[Vexel Skies] §fEstrutura desmontada de volta ao mundo!"), true);
                else player.displayClientMessage(new TextComponent("§eNenhuma estrutura multi-bloco proxima para desmontar."), true);
            }
            return InteractionResult.SUCCESS;
        }
    }

    public static class GravetoEncantadoItem extends Item {
        private final int modo;
        public GravetoEncantadoItem(Properties p, int modo) { super(p); this.modo = modo; }
        @Override public boolean isFoil(ItemStack stack) { return true; }
        @Override
        public InteractionResult useOn(UseOnContext ctx) {
            Level level = ctx.getLevel();
            if (!level.isClientSide && ctx.getPlayer() != null) {
                BlockPos pos = ctx.getClickedPos();
                if (modo == 1) {
                    VexelBodyEntity.criarEsferaMadeira(level, pos.above());
                    ctx.getPlayer().displayClientMessage(new TextComponent("§6[Vexel Skies] §fEsfera de Madeira gerada!"), true);
                } else if (modo == 2) {
                    VexelBodyEntity.criarBlocoUnico(level, pos);
                    ctx.getPlayer().displayClientMessage(new TextComponent("§a[Vexel Skies] §fFisica aplicada em 1 bloco!"), true);
                } else if (modo == 3) {
                    List<VexelBodyEntity> perto = level.getEntitiesOfClass(VexelBodyEntity.class, new AABB(pos.above()).inflate(1.8));
                    for (VexelBodyEntity ent : perto) {
                        if (ent.getQuantidadeBlocos() == 1) {
                            ent.desmontarParaMundo();
                            ctx.getPlayer().displayClientMessage(new TextComponent("§b[Vexel Skies] §fBloco unico desmontado!"), true);
                            return InteractionResult.SUCCESS;
                        } else {
                            ctx.getPlayer().displayClientMessage(new TextComponent("§cUse o bloco Ship Disassembler para desmontar estruturas grandes!"), true);
                            return InteractionResult.SUCCESS;
                        }
                    }
                }
            }
            return InteractionResult.SUCCESS;
        }
    }
}
