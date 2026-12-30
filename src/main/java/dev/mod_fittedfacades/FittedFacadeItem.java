package dev.mod_fittedfacades;

import java.util.List;

import appeng.facade.FacadePart;
import appeng.items.parts.FacadeItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class FittedFacadeItem extends FacadeItem {
    FittedFacadeItem(Properties properties) {
        super(properties);
    }

    // Both AE2's placement handler and its static facade factory dispatch here.
    @Override
    public FacadePart createPartFromItemStack(ItemStack stack, Direction side) {
        if (getTextureItem(stack).isEmpty()) return null;
        return Fitted.create(getTextureBlockState(stack), side, Finish.of(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        lines.add(Component.translatable("tooltip.fittedfacades." + Finish.of(stack).getSerializedName())
                .withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.fittedfacades.fit").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.fittedfacades.craft").withStyle(ChatFormatting.DARK_GRAY));
    }
}
