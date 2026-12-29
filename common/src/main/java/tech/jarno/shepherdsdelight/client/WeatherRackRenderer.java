package tech.jarno.shepherdsdelight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import tech.jarno.shepherdsdelight.block.WeatherRackBlockEntity;

/** Draws the food lying flat on the rack. */
public class WeatherRackRenderer implements BlockEntityRenderer<WeatherRackBlockEntity, WeatherRackRenderer.State> {
    private static final float ITEM_SCALE = 0.38F;

    private final ItemModelResolver items;

    public WeatherRackRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        private final ItemStackRenderState[] food = new ItemStackRenderState[WeatherRackBlockEntity.SLOTS];
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(WeatherRackBlockEntity rack, State state, float partialTicks, Vec3 camera,
                                   ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(rack, state, partialTicks, camera, breakProgress);
        int seed = (int) rack.getBlockPos().asLong();
        for (int slot = 0; slot < state.food.length; slot++) {
            state.food[slot] = new ItemStackRenderState();
            this.items.updateForTopItem(state.food[slot], rack.getItem(slot), ItemDisplayContext.FIXED, rack.getLevel(), null, seed + slot);
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (int slot = 0; slot < state.food.length; slot++) {
            if (state.food[slot] == null || state.food[slot].isEmpty()) {
                continue;
            }
            Vec3 offset = WeatherRackBlockEntity.slotOffset(slot);
            pose.pushPose();
            pose.translate(offset.x, offset.y, offset.z);
            pose.last().rotate(Axis.XP.rotationDegrees(90.0F));
            pose.last().rotate(Axis.ZP.rotationDegrees(180.0F));
            pose.scale(ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);
            state.food[slot].submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}
