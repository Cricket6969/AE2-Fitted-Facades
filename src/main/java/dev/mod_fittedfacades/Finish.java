package dev.mod_fittedfacades;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;

/** Wire values are fixed. Unmarked facades from the original release use iron. */
public enum Finish implements StringRepresentable {
    IRON("iron", 0), GOLD("gold", 1), DIAMOND("diamond", 2), NETHERITE("netherite", 3);

    public static final Codec<Finish> CODEC = StringRepresentable.fromEnum(Finish::values);
    private final String name;
    public final int bits;

    Finish(String name, int bits) {
        this.name = name;
        this.bits = bits;
    }

    @Override public String getSerializedName() { return name; }

    public static Finish fromBits(int bits) {
        return switch (bits & 3) {
            case 1 -> GOLD;
            case 2 -> DIAMOND;
            case 3 -> NETHERITE;
            default -> IRON;
        };
    }

    public static Finish of(ItemStack stack) {
        return stack.getOrDefault(FittedFacades.FINISH.get(), IRON);
    }

    public ItemStack apply(ItemStack stack) {
        if (this == IRON) stack.remove(FittedFacades.FINISH.get());
        else stack.set(FittedFacades.FINISH.get(), this);
        return stack;
    }
}
