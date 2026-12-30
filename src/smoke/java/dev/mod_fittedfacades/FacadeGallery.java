package dev.mod_fittedfacades;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

import appeng.api.parts.IPartItem;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.blockentity.networking.CableBusBlockEntity;
import appeng.client.render.cablebus.CableBusRenderState;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.items.parts.FacadeItem;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.model.IQuadTransformer;

/** Photograph real cable buses in an isolated flat world and measure the actual rendered floor openings. */
@EventBusSubscriber(modid = "fittedfacades", value = Dist.CLIENT)
public final class FacadeGallery {
    private record Camera(double x, double y, double z, double tx, double ty, double tz, int fov) {}
    private record View(String name, Camera camera, int width, int bay, Supplier<IPartItem<?>> cable) {
        View(String name, Camera camera) {
            this(name, camera, name.startsWith("standard") ? 0 : 4, 0, null);
        }
    }

    // Scale distance with the outside of the rim, keeping the angle and lens fixed.
    private static View closeup(String name, int width, int bay, Supplier<IPartItem<?>> cable) {
        double size = (width + 1) / 16.0;
        double target = 1 + .22 * size;
        var camera = new Camera(.5 - 1.32 * size, target + 2.03 * size, .5 - 2.05 * size,
                .5, target, .5, 30);
        return new View("close-" + name, camera, width, bay, cable);
    }
    private static final Camera ROOM = new Camera(-.75, 2.55, -1.03, .76, 1.31, .49, 32);
    private static final Camera DETAIL = new Camera(.17, 1.96, .04, .52, 1.08, .50, 30);
    private static final Camera THROUGH = new Camera(.5, 2.18, .48, .5, 1, .5, 30);
    private static final Camera ROW = new Camera(.25, 2.75, -2.35, .50, 1.43, .5, 35);
    private static final View[] VIEWS = {
        new View("standard", ROOM), new View("standard-detail", DETAIL),
        new View("fitted", ROOM), new View("fitted-detail", DETAIL),
        new View("through", THROUGH), new View("opaque", ROW),
        closeup("glass", 4, -2, () -> AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT)),
        closeup("covered", 6, -1, () -> AEParts.COVERED_CABLE.item(AEColor.CYAN)),
        closeup("smart", 6, 0, () -> AEParts.SMART_CABLE.item(AEColor.CYAN)),
        closeup("dense-covered", 10, 1, () -> AEParts.COVERED_DENSE_CABLE.item(AEColor.WHITE)),
        closeup("dense-smart", 10, 2, () -> AEParts.SMART_DENSE_CABLE.item(AEColor.WHITE)),
        closeup("gold", 4, -1, () -> AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT)),
        closeup("diamond", 4, 0, () -> AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT)),
        closeup("netherite", 4, 1, () -> AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT))
    };
    private static boolean start, running;
    private static int tabTicks;
    private static int timeout, index, waitTicks;
    private static BlockPos base;
    private static CompletableFuture<Void> prepared;

    @SubscribeEvent public static void onScreen(ScreenEvent.Render.Post event) {
        var client = Minecraft.getInstance();
        if (!Boolean.getBoolean("fittedfacades.gallery") || start || running || client.getOverlay() != null
                || client.level != null || client.screen == null) return;
        if (!new File("").getAbsoluteFile().getName().equals("smokeRun"))
            throw new IllegalStateException("Gallery requires the isolated smokeRun directory");
        client.options.pauseOnLostFocus = false;
        start = true;
    }

    @SubscribeEvent public static void onTick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        if (start) {
            start = false;
            running = true;
            var settings = new LevelSettings("Facade gallery", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                    true, new GameRules(), WorldDataConfiguration.DEFAULT);
            client.createWorldOpenFlows().createFreshLevel("Gallery-" + System.currentTimeMillis(), settings,
                    new WorldOptions(42L, false, false), access -> access.registryOrThrow(Registries.WORLD_PRESET)
                            .getOrThrow(WorldPresets.FLAT).createWorldDimensions(), client.screen);
            return;
        }
        if (!running || index == VIEWS.length) return;
        if (++timeout > 2400) throw new AssertionError("Gallery timeout on " + VIEWS[index].name);
        var server = client.getSingleplayerServer();
        if (client.level == null || client.player == null || server == null || client.player.tickCount < 15) return;
        // Use the existing world warm-up so the animated sea lanterns stay in sync with the gallery.
        if (tabTicks < 15) {
            captureCreativeTab(client);
            return;
        }
        if (client.player.tickCount < 30) return;
        if (base == null) base = client.player.blockPosition().above(40);
        var view = VIEWS[index];
        var finish = switch (view.name) {
            case "close-gold" -> Finish.GOLD;
            case "close-diamond" -> Finish.DIAMOND;
            case "close-netherite" -> Finish.NETHERITE;
            default -> Finish.IRON;
        };
        var pos = view.cable != null ? base.north(finish == Finish.IRON ? 8 : -8).east(8 * view.bay)
                : view.camera == ROW ? base.east(8) : base;
        client.options.hideGui = true;
        client.getToasts().clear();
        if (prepared == null) {
            var cam = view.camera;
            client.options.fov().set(cam.fov);
            prepared = server.submit(() -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                var level = player.serverLevel();
                player.setGameMode(GameType.SPECTATOR);
                double dx = cam.x - cam.tx, dz = cam.tz - cam.z;
                player.teleportTo(level, pos.getX() + cam.x, pos.getY() + cam.y - 1.62, pos.getZ() + cam.z,
                        (float) Math.toDegrees(Math.atan2(dx, dz)),
                        (float) Math.toDegrees(Math.atan2(cam.y - cam.ty, Math.hypot(dx, dz))));
                switch (view.name) {
                    case "standard" -> { room(level, pos); glass(level, pos); }
                    case "fitted" -> cover(level, pos, true);
                    case "opaque" -> { room(level, pos); row(level, pos); }
                    default -> {
                        if (view.cable != null) singleCable(level, pos, view.cable.get(), finish);
                    }
                }
            });
            waitTicks = view.cable != null || view.camera == ROOM || view.camera == ROW ? 60 : 25;
            return;
        }
        if (!prepared.isDone()) return;
        prepared.join();
        if (client.getOverlay() != null || client.screen != null || --waitTicks > 0) return;
        try (var shot = Screenshot.takeScreenshot(client.getMainRenderTarget())) {
            shot.writeToFile(new File("../facade-" + view.name + ".png"));
        } catch (IOException e) { throw new RuntimeException(e); }
        LogUtils.getLogger().info("Captured facade-{}", view.name);
        if (view.camera == ROW) {
            verifyOpening(client, pos.east(), 4);
            verifyOpening(client, pos, 6);
            verifyOpening(client, pos.west(), 10);
        } else verifyOpening(client, pos, view.width, finish);
        prepared = null;
        if (++index == VIEWS.length) {
            var stack = FittedFacades.ITEM.get().createFacadeForItemUnchecked(new ItemStack(Blocks.POLISHED_DEEPSLATE));
            for (var material : Finish.values()) {
                material.apply(stack);
                var preview = client.getItemRenderer().getModel(stack, client.level, client.player, 0)
                        .getRenderPasses(stack, false).getFirst().getQuads(null, null, RandomSource.create(1));
                String prefix = material == Finish.IRON ? "" : material.getSerializedName() + "_";
                if (preview.size() != 48 || preview.stream().filter(quad -> quad.getSprite().contents().name()
                        .getPath().equals("block/polished_deepslate")).count() != 24 ||
                        preview.stream().filter(quad -> quad.getSprite().contents().name().getPath()
                                .equals("block/bracket_" + prefix + "edge")).count() != 24)
                    throw new AssertionError("Incorrect inventory preview for " + material);
            }
            for (var item : java.util.List.of(FittedFacades.DIAMOND.get(), FittedFacades.NETHERITE.get())) {
                if (client.getItemRenderer().getModel(new ItemStack(item), client.level, client.player, 0)
                        == client.getModelManager().getMissingModel()) throw new AssertionError("Missing nugget " + item);
            }
            LogUtils.getLogger().info("Fitted facade client checks passed");
            client.stop();
        }
    }

    private static void captureCreativeTab(Minecraft client) {
        var tab = BuiltInRegistries.CREATIVE_MODE_TAB.get(
                ResourceLocation.fromNamespaceAndPath(FittedFacades.ID, "facades"));
        if (tabTicks++ == 0) {
            // The test world opens the correct tab even if AE2's tabs are on another page.
            try {
                var selected = CreativeModeInventoryScreen.class.getDeclaredField("selectedTab");
                selected.setAccessible(true);
                selected.set(null, tab);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
            client.setScreen(new CreativeModeInventoryScreen(client.player, client.player.connection.enabledFeatures(), false) {
                @Override public void render(GuiGraphics graphics, int x, int y, float ticks) {
                    super.render(graphics, -100, -100, ticks);
                }
            });
        }
        client.getToasts().clear();
        if (tabTicks != 15) return;
        if (!(client.screen instanceof CreativeModeInventoryScreen screen)
                || !screen.getCurrentPage().getVisibleTabs().contains(tab) || tab.getDisplayItems().isEmpty())
            throw new AssertionError("Fitted Facades tab unavailable");
        var icon = tab.getIconItem();
        var iconModel = client.getItemRenderer().getModel(icon, client.level, client.player, 0);
        if (!iconModel.getParticleIcon().contents().name().equals(
                ResourceLocation.fromNamespaceAndPath(FittedFacades.ID, "item/tab_icon"))
                || tab.getDisplayItems().stream().anyMatch(s -> s.has(DataComponents.CUSTOM_MODEL_DATA)))
            throw new AssertionError("Incorrect tab icon or icon model leaked into the inventory");
        try (var shot = Screenshot.takeScreenshot(client.getMainRenderTarget())) {
            shot.writeToFile(new File("creative-tab.png"));
        } catch (IOException e) { throw new RuntimeException(e); }
        client.setScreen(null);
    }

    private static void room(ServerLevel level, BlockPos center) {
        level.setDayTime(6000);
        for (int x = -3; x <= 3; x++) {
            for (int z = -4; z <= 3; z++) {
                if (z != 0 || Math.abs(x) > 1)
                    level.setBlock(center.offset(x, 0, z), (z == 2 ? Blocks.DEEPSLATE_TILES :
                            Blocks.POLISHED_DEEPSLATE).defaultBlockState(), 2);
                level.setBlock(center.offset(x, -3, z), (Math.abs(z) <= 1 ? Blocks.SEA_LANTERN :
                        Blocks.WAXED_OXIDIZED_CUT_COPPER).defaultBlockState(), 2);
            }
            for (int y = 1; y <= 4; y++) {
                var wall = y == 1 ? Blocks.DEEPSLATE_BRICKS : Math.abs(x) == 2 ?
                        Blocks.WAXED_WEATHERED_CUT_COPPER : Blocks.GRAY_CONCRETE;
                level.setBlock(center.offset(x, y, 3), wall.defaultBlockState(), 2);
                level.setBlock(center.offset(3, y, x), wall.defaultBlockState(), 2);
            }
        }
    }

    private static void glass(ServerLevel level, BlockPos pos) {
        for (var side : new Direction[]{Direction.EAST, Direction.WEST})
            level.setBlockAndUpdate(pos.relative(side), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        level.setBlockAndUpdate(pos.above().east(), Blocks.CHEST.defaultBlockState());
        level.setBlockAndUpdate(pos.below(2).south(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        for (int y = -2; y <= 1; y++)
            PartHelper.setPart(level, pos.above(y), null, null, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
        PartHelper.setPart(level, pos.above(), Direction.EAST, null, AEParts.STORAGE_BUS.asItem());
        cover(level, pos, false);
    }

    private static void singleCable(ServerLevel level, BlockPos pos, IPartItem<?> item, Finish finish) {
        room(level, pos);
        level.setBlockAndUpdate(pos.west(), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        level.setBlockAndUpdate(pos.east(), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        level.setBlockAndUpdate(pos.below(2).south(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        level.setBlockAndUpdate(pos.below(2), AEBlocks.CONTROLLER.block().defaultBlockState());
        level.setBlockAndUpdate(pos.above(3), AEBlocks.DRIVE.block().defaultBlockState());
        for (int y = -1; y <= 2; y++) PartHelper.setPart(level, pos.above(y), null, null, item);
        cover(level, pos, true, finish);
    }

    private static void row(ServerLevel level, BlockPos pos) {
        for (int y = -1; y <= 1; y++) {
            PartHelper.setPart(level, pos.east().above(y), null, null, AEParts.GLASS_CABLE.item(AEColor.PURPLE));
            PartHelper.setPart(level, pos.above(y), null, null, AEParts.COVERED_CABLE.item(AEColor.CYAN));
            PartHelper.setPart(level, pos.west().above(y), null, null, AEParts.SMART_DENSE_CABLE.item(AEColor.WHITE));
        }
        for (int x = -1; x <= 1; x++) {
            var p = pos.east(x);
            level.setBlockAndUpdate(p.below(2), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
            level.setBlockAndUpdate(p.above(2), AEBlocks.DRIVE.block().defaultBlockState());
            cover(level, p, true);
        }
    }

    private static void cover(ServerLevel level, BlockPos pos, boolean fitted) {
        cover(level, pos, fitted, Finish.IRON);
    }

    private static void cover(ServerLevel level, BlockPos pos, boolean fitted, Finish finish) {
        var host = PartHelper.getPartHost(level, pos);
        var container = host.getFacadeContainer();
        if (container.getFacade(Direction.UP) != null) container.removeFacade(host, Direction.UP);
        var stone = Blocks.POLISHED_DEEPSLATE;
        var part = fitted ? Fitted.create(stone.defaultBlockState(), Direction.UP, finish) : FacadeItem.createFacade(
                AEItems.FACADE.asItem().createFacadeForItem(new ItemStack(stone), false), Direction.UP);
        if (part == null || !container.addFacade(part)) throw new AssertionError("Could not install facade at " + pos);
        host.markForUpdate();
    }

    private static void verifyOpening(Minecraft client, BlockPos pos, int width) {
        verifyOpening(client, pos, width, Finish.IRON);
    }

    private static void verifyOpening(Minecraft client, BlockPos pos, int width, Finish finish) {
        if (!(client.level.getBlockEntity(pos) instanceof CableBusBlockEntity bus))
            throw new AssertionError("Missing bus " + pos);
        var state = bus.getBlockState();
        var model = client.getBlockRenderer().getBlockModel(state);
        var data = model.getModelData(client.level, pos, state, bus.getModelData());
        var render = data.get(CableBusRenderState.PROPERTY);
        if (render == null || !render.getFacades().containsKey(Direction.UP)
                || !render.getConnectionTypes().containsKey(Direction.UP))
            throw new AssertionError("Missing facade or connection at " + pos);
        int bolts = 0;
        for (var quad : model.getQuads(state, null, RandomSource.create(42), data, RenderType.cutout())) {
            var id = quad.getSprite().contents().name();
            if (!id.getNamespace().equals("fittedfacades") || !id.getPath().startsWith("block/bracket_")) continue;
            if (width == 0) throw new AssertionError("Bracket on ordinary facade " + pos);
            String prefix = finish == Finish.IRON ? "" : finish.getSerializedName() + "_";
            if (quad.getDirection() == Direction.UP && id.getPath().equals("block/bracket_" + prefix + "base")
                    && Float.intBitsToFloat(quad.getVertices()[IQuadTransformer.POSITION + 1]) == 17 / 16f) bolts++;
        }
        if (width > 0 && bolts != 4) throw new AssertionError("Expected 4 bracket bolts at " + pos + ", got " + bolts);
        // The front of a 16x16 tile must be fully covered except for the exact cable footprint.
        float area = 0;
        for (var quad : model.getQuads(state, null, RandomSource.create(42), data, RenderType.solid())) {
            float x0 = 16, x1 = 0, z0 = 16, z1 = 0;
            boolean top = true;
            int[] vertices = quad.getVertices();
            for (int i = IQuadTransformer.POSITION; i < vertices.length; i += IQuadTransformer.STRIDE) {
                float x = 16 * Float.intBitsToFloat(vertices[i]), z = 16 * Float.intBitsToFloat(vertices[i + 2]);
                if (Float.intBitsToFloat(vertices[i + 1]) < .9999f) top = false;
                x0 = Math.min(x0, x); x1 = Math.max(x1, x);
                z0 = Math.min(z0, z); z1 = Math.max(z1, z);
            }
            if (!top) continue;
            float low = 8 - width / 2f, high = 8 + width / 2f;
            if (width > 0 && x0 < high && x1 > low && z0 < high && z1 > low)
                throw new AssertionError("Facade covers the cable at " + pos);
            area += (x1 - x0) * (z1 - z0);
        }
        if (Math.abs(area - (256 - width * width)) > .01f)
            throw new AssertionError("Incorrect facade area " + area + " for width " + width + " at " + pos);
    }
}
