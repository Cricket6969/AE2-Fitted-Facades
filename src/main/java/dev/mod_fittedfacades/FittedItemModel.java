package dev.mod_fittedfacades;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import appeng.client.render.DelegateBakedModel;
import appeng.client.render.cablebus.CubeBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Inventory and held-item preview. The in-world aperture is sized by the actual connection. */
@EventBusSubscriber(modid = FittedFacades.ID, value = Dist.CLIENT)
public final class FittedItemModel extends DelegateBakedModel {
    private record Preview(TextureAtlasSprite sprite, Finish finish) {}
    private final Map<Preview, List<BakedModel>> previews = new ConcurrentHashMap<>();

    private FittedItemModel(BakedModel base) {
        super(base);
    }

    @SubscribeEvent
    public static void onBake(ModelEvent.ModifyBakingResult event) {
        var id = ModelResourceLocation.inventory(FittedFacades.ITEM.getId());
        event.getModels().computeIfPresent(id, (key, base) -> new FittedItemModel(base));
    }

    @Override public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
        var state = FittedFacades.ITEM.get().getTextureBlockState(stack);
        var model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
        return previews.computeIfAbsent(new Preview(model.getParticleIcon(ModelData.EMPTY), Finish.of(stack)), this::preview);
    }

    private List<BakedModel> preview(Preview preview) {
        var frame = new CubeBuilder();
        frame.setTexture(preview.sprite());
        frame.addCube(0, 0, 7, 16, 5, 9);
        frame.addCube(0, 11, 7, 16, 16, 9);
        frame.addCube(0, 5, 7, 5, 11, 9);
        frame.addCube(11, 5, 7, 16, 11, 9);
        // A one-pixel lip stays legible at inventory scale without covering the hole.
        String prefix = preview.finish() == Finish.IRON ? "" : preview.finish().getSerializedName() + "_";
        frame.setTexture(Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(
                ResourceLocation.fromNamespaceAndPath(FittedFacades.ID, "block/bracket_" + prefix + "edge")));
        frame.addCube(4, 4, 9, 12, 5, 10);
        frame.addCube(4, 11, 9, 12, 12, 10);
        frame.addCube(4, 5, 9, 5, 11, 10);
        frame.addCube(11, 5, 9, 12, 11, 10);
        List<BakedQuad> quads = List.copyOf(frame.getOutput());
        return List.of(new DelegateBakedModel(getBaseModel()) {
            @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
                return side == null ? quads : List.of();
            }

            @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random,
                                                       ModelData data, RenderType type) {
                return getQuads(state, side, random);
            }
        });
    }
}
