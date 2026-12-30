package dev.mod_fittedfacades;

import java.util.EnumSet;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

final class Nuggets {
    private static final TagKey<Item> DIAMOND = tag("diamond");
    private static final TagKey<Item> NETHERITE = tag("netherite");
    private static final TagKey<Item> IRON = tag("iron");
    private static final TagKey<Item> GOLD = tag("gold");
    private static final EnumSet<Finish> namedProviders = EnumSet.noneOf(Finish.class);

    private static TagKey<Item> tag(String name) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "nuggets/" + name));
    }

    static void register(IEventBus bus) {
        var conditions = DeferredRegister.create(NeoForgeRegistries.CONDITION_SERIALIZERS, FittedFacades.ID);
        conditions.register("needs_nugget", () -> Needed.CODEC);
        conditions.register(bus);
        bus.addListener(Nuggets::findProviders);
    }

    // Some mods register conventional names without contributing to the common tags.
    // Wait until every mod has registered its items, independent of load order.
    private static void findProviders(FMLCommonSetupEvent event) {
        for (var id : BuiltInRegistries.ITEM.keySet()) {
            var finish = named(id);
            if (finish != null) namedProviders.add(finish);
        }
    }

    private static Finish named(ResourceLocation id) {
        if (id.getNamespace().equals(FittedFacades.ID)) return null;
        return switch (id.getPath()) {
            case "diamond_nugget", "nugget_diamond" -> Finish.DIAMOND;
            case "netherite_nugget", "nugget_netherite" -> Finish.NETHERITE;
            default -> null;
        };
    }

    static Finish identify(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (stack.getItem() instanceof Fallback fallback)
            return needed(fallback.finish) ? fallback.finish : null;
        if (stack.is(Items.IRON_NUGGET) || stack.is(IRON)) return Finish.IRON;
        if (stack.is(Items.GOLD_NUGGET) || stack.is(GOLD)) return Finish.GOLD;
        if (stack.is(DIAMOND)) return Finish.DIAMOND;
        if (stack.is(NETHERITE)) return Finish.NETHERITE;
        return named(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    private static TagKey<Item> providerTag(Finish finish) {
        return switch (finish) {
            case DIAMOND -> DIAMOND;
            case NETHERITE -> NETHERITE;
            default -> throw new IllegalArgumentException("Vanilla supplies this material");
        };
    }

    // Stable registry IDs keep existing stacks readable when a pack adds a provider.
    // The fallback items themselves stay out of the tags used to detect providers.
    static boolean needed(Finish finish) {
        return !namedProviders.contains(finish)
                && !BuiltInRegistries.ITEM.getTagOrEmpty(providerTag(finish)).iterator().hasNext();
    }

    static final class Fallback extends Item {
        final Finish finish;

        Fallback(Properties properties, Finish finish) {
            super(properties);
            this.finish = finish;
        }

        @Override public boolean isEnabled(FeatureFlagSet flags) {
            return super.isEnabled(flags) && needed(finish);
        }
    }

    // Recipe conditions must read the incoming tags, including on /reload.
    private record Needed(Finish finish) implements ICondition {
        static final MapCodec<Needed> CODEC = Finish.CODEC.fieldOf("material").xmap(Needed::new, Needed::finish);

        @Override public boolean test(IContext context) {
            return !namedProviders.contains(finish) && context.getTag(providerTag(finish)).isEmpty();
        }

        @Override public MapCodec<Needed> codec() { return CODEC; }
    }

    private Nuggets() {}
}
