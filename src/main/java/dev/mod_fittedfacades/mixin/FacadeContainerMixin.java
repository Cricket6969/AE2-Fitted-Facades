package dev.mod_fittedfacades.mixin;

import appeng.facade.FacadeContainer;
import appeng.parts.CableBusStorage;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.mod_fittedfacades.Fitted;
import dev.mod_fittedfacades.Finish;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** AE2 serializes only mimicked block states. Keep an independent bit per fitted face. */
@Mixin(value = FacadeContainer.class, remap = false)
abstract class FacadeContainerMixin {
    @Shadow @Final private CableBusStorage storage;
    @Unique private static final String fittedfacades$KEY = "fittedfacades:sides";
    @Unique private static final String fittedfacades$FINISHES = "fittedfacades:finishes";

    @Unique
    private int fittedfacades$mask() {
        int mask = 0;
        for (Direction side : Direction.values()) {
            if (Fitted.isFitted(storage.getFacade(side))) mask |= 1 << side.ordinal();
        }
        return mask;
    }

    @Unique
    private int fittedfacades$finishes() {
        int bits = 0;
        for (Direction side : Direction.values()) {
            if (storage.getFacade(side) instanceof Fitted fitted)
                bits |= fitted.finish.bits << (2 * side.ordinal());
        }
        return bits;
    }

    @Unique
    private void fittedfacades$restore(int mask, int bits) {
        if (mask == 0) return;
        for (Direction side : Direction.values()) {
            if ((mask & (1 << side.ordinal())) == 0) continue;
            var part = storage.getFacade(side);
            if (part != null) storage.setFacade(side, Fitted.create(part.getBlockState(), side,
                    Finish.fromBits(bits >>> (2 * side.ordinal()))));
        }
    }

    @Inject(method = "writeToNBT", at = @At("RETURN"))
    private void fittedfacades$save(CompoundTag tag, HolderLookup.Provider lookup, CallbackInfo ci) {
        int mask = fittedfacades$mask();
        if (mask != 0) tag.putByte(fittedfacades$KEY, (byte) mask);
        else tag.remove(fittedfacades$KEY);
        int bits = fittedfacades$finishes();
        if (bits != 0) tag.putShort(fittedfacades$FINISHES, (short) bits);
        else tag.remove(fittedfacades$FINISHES);
    }

    @Inject(method = "readFromNBT", at = @At("RETURN"))
    private void fittedfacades$load(CompoundTag tag, HolderLookup.Provider lookup, CallbackInfo ci) {
        fittedfacades$restore(tag.getByte(fittedfacades$KEY), tag.getShort(fittedfacades$FINISHES));
    }

    // AE2 always starts with a six-bit occupancy byte. A flagged prefix is unambiguous
    // and leaves packets for ordinary cables byte-for-byte unchanged.
    @Inject(method = "writeToStream", at = @At("HEAD"))
    private void fittedfacades$send(RegistryFriendlyByteBuf buf, CallbackInfo ci) {
        int mask = fittedfacades$mask();
        if (mask == 0) return;
        // Bit 6 signals two extra bytes only when a non-iron finish is present.
        int bits = fittedfacades$finishes();
        buf.writeByte(0x80 | mask | (bits == 0 ? 0 : 0x40));
        if (bits != 0) buf.writeShort(bits);
    }

    @WrapMethod(method = "readFromStream")
    private boolean fittedfacades$receive(RegistryFriendlyByteBuf buf, Operation<Boolean> original) {
        int previous = fittedfacades$mask();
        int previousBits = fittedfacades$finishes();
        int header = buf.getByte(buf.readerIndex()) < 0 ? buf.readUnsignedByte() : 0;
        int mask = header & 63;
        int bits = (header & 0x40) != 0 ? buf.readUnsignedShort() : 0;
        boolean changed = original.call(buf);
        fittedfacades$restore(mask, bits);
        return changed || mask != previous || bits != previousBits;
    }
}
