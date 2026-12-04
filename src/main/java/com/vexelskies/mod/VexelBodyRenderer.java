package com.vexelskies.mod;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public class VexelBodyRenderer extends EntityRenderer<VexelBodyEntity> {
    public VexelBodyRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override
    public void render(VexelBodyEntity ent, float yaw, float partialTicks, PoseStack pose, MultiBufferSource buffer, int light) {
        pose.pushPose();
        pose.mulPose(Vector3f.ZP.rotationDegrees(ent.getRotZ()));
        BlockRenderDispatcher disp = Minecraft.getInstance().getBlockRenderer();
        boolean mirando = Minecraft.getInstance().crosshairPickEntity == ent;
        if (ent.getBlocosLocais().isEmpty()) {
            pose.translate(-0.5, -0.5, -0.5);
            disp.renderSingleBlock(Blocks.OAK_PLANKS.defaultBlockState(), pose, buffer, light, OverlayTexture.NO_OVERLAY);
        } else {
            for (VexelBodyEntity.BlocoLocal b : ent.getBlocosLocais()) {
                pose.pushPose();
                pose.translate(b.dx - 0.5, b.dy - 0.5, b.dz - 0.5);
                disp.renderSingleBlock(b.state, pose, buffer, light, OverlayTexture.NO_OVERLAY);
                if (mirando) {
                    LevelRenderer.renderLineBox(pose, buffer.getBuffer(RenderType.lines()), -0.002, -0.002, -0.002, 1.002, 1.002, 1.002, 0.0f, 0.0f, 0.0f, 0.65f);
                }
                pose.popPose();
            }
        }
        pose.popPose();
        super.render(ent, yaw, partialTicks, pose, buffer, light);
    }

    @Override
    public ResourceLocation getTextureLocation(VexelBodyEntity ent) { return TextureAtlas.LOCATION_BLOCKS; }

    @Mod.EventBusSubscriber(modid = VexelSkiesMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ClientInit {
        @SubscribeEvent
        public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(VexelSkiesMod.VEXEL_BODY.get(), VexelBodyRenderer::new);
        }
    }
}
