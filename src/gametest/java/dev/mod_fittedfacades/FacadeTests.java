package dev.mod_fittedfacades;

import java.util.List;
import appeng.api.parts.PartHelper;
import appeng.api.parts.IPartItem;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.facade.FacadeContainer;
import appeng.facade.FacadePart;
import appeng.items.parts.FacadeItem;
import appeng.parts.CableBusStorage;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("fittedfacades")
@EventBusSubscriber(modid = "fittedfacades", bus = EventBusSubscriber.Bus.MOD)
@PrefixGameTestTemplate(false)
public final class FacadeTests {
    private static final ResourceLocation TEST_NETHERITE = ResourceLocation.parse("fixture:nugget_netherite");

    @SubscribeEvent
    public static void registerTestProvider(RegisterEvent event) {
        if (Boolean.getBoolean("fittedfacades.netheriteProvider"))
            event.register(Registries.ITEM, TEST_NETHERITE, () -> new Item(new Item.Properties()));
    }

    @GameTest(template = "empty")
    public static void denseCableAndAllSixSides(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(2, 2, 2));
        IPartItem<?> item = AEParts.SMART_DENSE_CABLE.item(AEColor.BLUE);
        if (ModList.get().isLoaded("ae2compression")) {
            item = (IPartItem<?>) BuiltInRegistries.ITEM.get(ResourceLocation.parse("ae2compression:netherite_blue_smart_dense_cable"));
        }
        PartHelper.setPart(level, pos, null, null, item);
        var host = PartHelper.getPartHost(level, pos);
        var stack = craft(h, Blocks.STONE);
        for (var side : Direction.values()) {
            var part = FacadeItem.createFacade(stack, side);
            h.assertTrue(FacadeItem.canPlaceFacade(host, part) && host.getFacadeContainer().addFacade(part),
                    "Dense cable rejected " + side);
        }
        var drops = Block.getDrops(level.getBlockState(pos), level, pos, level.getBlockEntity(pos));
        int count = drops.stream().filter(s -> ItemStack.isSameItemSameComponents(s, stack)).mapToInt(ItemStack::getCount).sum();
        h.assertTrue(count == 6, "Dense cable lost fitted facades");
        h.succeed();
    }

    private static ItemStack craft(GameTestHelper h, Block material) {
        return craft(h, material, Items.IRON_NUGGET, Finish.IRON);
    }

    private static ItemStack craft(GameTestHelper h, Block material, Item nugget, Finish finish) {
        var level = h.getLevel();
        var base = AEItems.FACADE.asItem().createFacadeForItem(new ItemStack(material), false);
        var grid = CraftingInput.of(2, 1, List.of(new ItemStack(nugget), base));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level).orElseThrow();
        var output = recipe.value().assemble(grid, level.registryAccess());
        h.assertTrue(output.is(FittedFacades.ITEM.get()) && output.getCount() == 1, "Wrong recipe output");
        var part = FacadeItem.createFacade(output, Direction.UP);
        h.assertTrue(part instanceof Fitted fitted && fitted.finish == finish && part.getBlockState().is(material)
                && ItemStack.matches(part.getItemStack(), output), "Lost material or finish " + finish);
        return output;
    }

    @GameTest(template = "empty")
    public static void nuggetProviders(GameTestHelper h) {
        boolean diamond = Boolean.getBoolean("fittedfacades.diamondProvider");
        boolean netherite = Boolean.getBoolean("fittedfacades.netheriteProvider");
        var mods = ModList.get();
        checkNugget(h, Finish.DIAMOND, Items.DIAMOND, FittedFacades.DIAMOND.get(),
                diamond || mods.isLoaded("silentgear") || mods.isLoaded("translocators"));
        checkNugget(h, Finish.NETHERITE, Items.NETHERITE_INGOT, FittedFacades.NETHERITE.get(),
                netherite || mods.isLoaded("immersiveengineering"));
        if (mods.isLoaded("silentgear"))
            craft(h, Blocks.STONE, BuiltInRegistries.ITEM.get(ResourceLocation.parse("silentgear:diamond_shard")), Finish.DIAMOND);
        if (mods.isLoaded("translocators"))
            craft(h, Blocks.STONE, BuiltInRegistries.ITEM.get(ResourceLocation.parse("translocators:diamond_nugget")), Finish.DIAMOND);
        if (mods.isLoaded("immersiveengineering"))
            craft(h, Blocks.STONE, BuiltInRegistries.ITEM.get(ResourceLocation.parse("immersiveengineering:nugget_netherite")), Finish.NETHERITE);
        if (diamond) {
            craft(h, Blocks.STONE, Items.PRISMARINE_SHARD, Finish.DIAMOND);
            craft(h, Blocks.STONE, Items.AMETHYST_SHARD, Finish.DIAMOND);
        }
        if (netherite) craft(h, Blocks.STONE, BuiltInRegistries.ITEM.get(TEST_NETHERITE), Finish.NETHERITE);
        craft(h, Blocks.STONE, Items.GOLD_NUGGET, Finish.GOLD);
        h.assertTrue(Nuggets.identify(new ItemStack(Items.DIAMOND)) == null, "Accepted whole diamond");
        h.succeed();
    }

    private static void checkNugget(GameTestHelper h, Finish finish, Item whole, Item local, boolean external) {
        var level = h.getLevel();
        h.assertTrue(local.isEnabled(level.enabledFeatures()) == !external, "Wrong fallback status " + finish);
        var split = CraftingInput.of(1, 1, List.of(new ItemStack(whole)));
        var pack = CraftingInput.of(3, 3, java.util.Collections.nCopies(9, new ItemStack(local)));
        var splitRecipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, split, level);
        var packRecipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, pack, level);
        if (external) {
            h.assertTrue(level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream()
                    .noneMatch(r -> r.id().getNamespace().equals(FittedFacades.ID)
                            && (r.value().matches(split, level) || r.value().matches(pack, level)))
                    && Nuggets.identify(new ItemStack(local)) == null, "Duplicate nugget enabled " + finish);
        } else {
            var nuggets = splitRecipe.orElseThrow().value().assemble(split, level.registryAccess());
            var ingot = packRecipe.orElseThrow().value().assemble(pack, level.registryAccess());
            h.assertTrue(nuggets.is(local) && nuggets.getCount() == 9 && ingot.is(whole) && ingot.getCount() == 1,
                    "Wrong 9 to 1 conversion " + finish);
            craft(h, Blocks.STONE, local, finish);
        }
    }

    @GameTest(template = "empty")
    public static void finishRoundTrip(GameTestHelper h) {
        var lookup = h.getLevel().registryAccess();
        var client = new FacadeContainer(new CableBusStorage(), side -> {});
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), lookup);
        try {
            for (int pass = 0; pass < 4; pass++) {
                var server = new FacadeContainer(new CableBusStorage(), side -> {});
                for (var side : Direction.values())
                    server.addFacade(Fitted.create(Blocks.STONE.defaultBlockState(), side, Finish.fromBits(pass + side.ordinal())));
                var nbt = new net.minecraft.nbt.CompoundTag();
                server.writeToNBT(nbt, lookup);
                var loaded = new FacadeContainer(new CableBusStorage(), side -> {});
                loaded.readFromNBT(nbt, lookup);
                loaded.writeToStream(buf);
                buf.writeInt(123456);
                h.assertTrue(client.readFromStream(buf), "No refresh for finish-only change");
                h.assertTrue(buf.readInt() == 123456 && !buf.isReadable(), "Finish packet overflow");
                for (var side : Direction.values()) {
                    var stack = server.getFacade(side).getItemStack();
                    h.assertTrue(ItemStack.matches(stack, client.getFacade(side).getItemStack()), "Wrong finish on " + side);
                    var decoded = ItemStack.parseOptional(lookup, (net.minecraft.nbt.CompoundTag)stack.save(lookup));
                    h.assertTrue(ItemStack.matches(stack, decoded), "Stack failed to round-trip");
                }
                buf.clear();
            }
        } finally { buf.release(); }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void craftPlaceAndBreak(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(2, 2, 2));
        PartHelper.setPart(level, pos, null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
        var stack = craft(h, Blocks.POLISHED_DEEPSLATE);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var hand = InteractionHand.MAIN_HAND;
        var held = stack.copyWithCount(2);
        player.setItemInHand(hand, held);
        var hit = new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        var context = new UseOnContext(player, hand, hit);
        var item = FittedFacades.ITEM.get();
        h.assertTrue(item.onItemUseFirst(held, context).consumesAction() && held.getCount() == 1, "Placement cost");
        h.assertTrue(!item.onItemUseFirst(held, context).consumesAction() && held.getCount() == 1, "Double placement");
        var host = PartHelper.getPartHost(level, pos);
        h.assertTrue(Fitted.isFitted(host.getFacadeContainer().getFacade(Direction.UP)), "Fitted side missing");
        var drops = Block.getDrops(level.getBlockState(pos), level, pos, level.getBlockEntity(pos));
        h.assertTrue(drops.size() == 2 && drops.stream().anyMatch(s -> ItemStack.matches(s, stack)), "Incorrect drops");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void mixedFacesSurviveReload(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(2, 2, 2));
        PartHelper.setPart(level, pos, null, null, AEParts.SMART_CABLE.item(AEColor.RED));
        var host = PartHelper.getPartHost(level, pos);
        var sides = host.getFacadeContainer();
        var log = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        sides.addFacade(Fitted.create(log, Direction.EAST));
        sides.addFacade(new FacadePart(log, Direction.DOWN));
        var crafted = craft(h, Blocks.IRON_BLOCK);
        sides.addFacade(FacadeItem.createFacade(crafted, Direction.WEST));
        var saved = host.getBlockEntity().saveWithoutMetadata(level.registryAccess());
        level.removeBlock(pos, false);
        var restored = PartHelper.getOrPlacePartHost(level, pos, true, null);
        restored.getBlockEntity().loadWithComponents(saved, level.registryAccess());
        var covers = restored.getFacadeContainer();
        var east = covers.getFacade(Direction.EAST);
        var west = covers.getFacade(Direction.WEST);
        var down = covers.getFacade(Direction.DOWN);
        h.assertTrue(Fitted.isFitted(east) && east.getBlockState() == log, "Rotated material lost");
        h.assertTrue(Fitted.isFitted(west) && ItemStack.matches(west.getItemStack(), crafted), "Wrong item after reload");
        h.assertTrue(!Fitted.isFitted(down) && down.getBlockState() == log && down.getItemStack().is(AEItems.FACADE.asItem()),
                "Ordinary cover changed");
        h.assertTrue(covers.getFacade(Direction.UP) == null, "Unexpected cover after reload");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void syncAllSideCombinations(GameTestHelper h) {
        var client = new FacadeContainer(new CableBusStorage(), side -> {});
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        try {
            for (int mask = 0; mask <= 64; mask++) {
                var server = new FacadeContainer(new CableBusStorage(), side -> {});
                var stone = Blocks.STONE.defaultBlockState();
                for (var side : Direction.values()) {
                    server.addFacade((mask & (1 << side.ordinal())) != 0
                            ? Fitted.create(stone, side) : new FacadePart(stone, side));
                }
                server.writeToStream(buf);
                if (mask % 64 == 0) h.assertTrue(buf.getUnsignedByte(buf.readerIndex()) == 63, "Ordinary header changed");
                buf.writeInt(123456);
                h.assertTrue(client.readFromStream(buf), "No refresh for mask " + mask);
                h.assertTrue(buf.readInt() == 123456 && !buf.isReadable(), "Incorrect packet length");
                for (var side : Direction.values()) {
                    var part = client.getFacade(side);
                    h.assertTrue(part != null && part.getBlockState() == stone &&
                            Fitted.isFitted(part) == Fitted.isFitted(server.getFacade(side)), "Sync " + side + " / " + mask);
                }
                buf.clear();
            }
            new FacadeContainer(new CableBusStorage(), side -> {}).writeToStream(buf);
            h.assertTrue(client.readFromStream(buf) && client.isEmpty(), "Removed covers still visible");
        } finally {
            buf.release();
        }
        h.succeed();
    }
}
