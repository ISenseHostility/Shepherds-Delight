package tech.jarno.shepherdsdelight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import tech.jarno.shepherdsdelight.block.WeatherRackBlockEntity;

/** Draws the food lying flat on the rack. */
public class WeatherRackRenderer implements BlockEntityRenderer<WeatherRackBlockEntity> {
    private static final float ITEM_SCALE = 0.38F;

    private final ItemRenderer itemRenderer;

    public WeatherRackRenderer(BlockEntityRendererProvider.Context context) {
        this.itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(WeatherRackBlockEntity rack, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        int seed = (int) rack.getBlockPos().asLong();
        for (int slot = 0; slot < WeatherRackBlockEntity.SLOTS; slot++) {
            ItemStack stack = rack.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            Vec3 offset = WeatherRackBlockEntity.slotOffset(slot);
            pose.pushPose();
            pose.translate(offset.x, offset.y, offset.z);
            pose.mulPose(Axis.XP.rotationDegrees(90.0F));
            pose.mulPose(Axis.ZP.rotationDegrees(180.0F));
            pose.scale(ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);
            this.itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED, light, overlay, pose, buffers, rack.getLevel(), seed + slot);
            pose.popPose();
        }
    }
}
