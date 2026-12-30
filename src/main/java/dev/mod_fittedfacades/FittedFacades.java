package dev.mod_fittedfacades;

import java.util.function.Supplier;

import appeng.api.ids.AECreativeTabIds;
import appeng.core.FacadeCreativeTab;
import appeng.core.definitions.AEItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(FittedFacades.ID)
public final class FittedFacades {
    public static final String ID = "fittedfacades";
    private static final String NAME = "fitted_cable_facade";
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    public static final DeferredItem<FittedFacadeItem> ITEM = ITEMS.registerItem(NAME, FittedFacadeItem::new);
    static final DeferredItem<Nuggets.Fallback> DIAMOND = ITEMS.registerItem("diamond_nugget",
            p -> new Nuggets.Fallback(p, Finish.DIAMOND));
    static final DeferredItem<Nuggets.Fallback> NETHERITE = ITEMS.registerItem("netherite_nugget",
            p -> new Nuggets.Fallback(p.fireResistant(), Finish.NETHERITE));
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ID);
    static final Supplier<DataComponentType<Finish>> FINISH =
            COMPONENTS.<Finish>registerComponentType("finish", builder -> builder.persistent(Finish.CODEC));
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, ID);
    static final Supplier<RecipeSerializer<FitRecipe>> RECIPE =
            SERIALIZERS.register(NAME, () -> new SimpleCraftingRecipeSerializer<>(FitRecipe::new));

    // Only the tab's display stack carries the custom model. Real facades keep their material.
    private static ItemStack tabIcon() {
        var icon = ITEM.get().createFacadeForItemUnchecked(new ItemStack(Items.POLISHED_DEEPSLATE));
        icon.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(730001));
        return icon;
    }

    public FittedFacades(IEventBus bus) {
        COMPONENTS.register(bus);
        Nuggets.register(bus);
        ITEMS.register(bus);
        SERIALIZERS.register(bus);
        var tabs = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
        tabs.register("facades", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.fittedfacades"))
                .icon(FittedFacades::tabIcon)
                .withTabsBefore(AECreativeTabIds.FACADES)
                .displayItems((parameters, output) -> {
                    if (Nuggets.needed(Finish.DIAMOND)) output.accept(DIAMOND.get());
                    if (Nuggets.needed(Finish.NETHERITE)) output.accept(NETHERITE.get());
                    for (var finish : Finish.values()) {
                        if (finish != Finish.IRON) output.accept(finish.apply(ITEM.get()
                                .createFacadeForItemUnchecked(new ItemStack(Items.POLISHED_DEEPSLATE))));
                    }
                    // Mirror the materials AE2 has already accepted for this set of loaded mods.
                    for (var facade : FacadeCreativeTab.getDisplayItems()) {
                        if (facade.is(AEItems.FACADE.get())) output.accept(facade.transmuteCopy(ITEM, 1));
                    }
                }).build());
        tabs.register(bus);
    }
}
