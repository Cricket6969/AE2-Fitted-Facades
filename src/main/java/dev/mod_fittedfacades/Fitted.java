package dev.mod_fittedfacades;

import appeng.api.parts.IFacadePart;
import appeng.facade.FacadePart;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Keep AE2's collision, rotation and material behavior. The item dropped is the fitted variant. */
public final class Fitted extends FacadePart {
    public final Finish finish;

    private Fitted(BlockState state, Direction side, Finish finish) {
        super(state, side);
        this.finish = finish;
    }

    public static FacadePart create(BlockState state, Direction side) {
        return create(state, side, Finish.IRON);
    }

    public static FacadePart create(BlockState state, Direction side, Finish finish) {
        return new Fitted(state, side, finish);
    }

    public static boolean isFitted(IFacadePart facade) {
        return facade instanceof Fitted;
    }

    @Override
    public ItemStack getItemStack() {
        return finish.apply(FittedFacades.ITEM.get().createFacadeForItemUnchecked(getTextureItem()));
    }
}
