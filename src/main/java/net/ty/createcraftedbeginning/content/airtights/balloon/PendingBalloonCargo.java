package net.ty.createcraftedbeginning.content.airtights.balloon;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.gas.GasStack;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public abstract class PendingBalloonCargo {
    private static final String COMPOUND_KEY_PENDING_GAS = "PendingGas";
    protected BalloonContents contents = BalloonContents.EMPTY;

    public boolean isEmpty() {
        return contents.isEmpty();
    }

    public void stage(ItemStack balloon) {
        contents = BalloonItem.getContentsOfBalloon(balloon);
    }

    public void clear() {
        contents = BalloonContents.EMPTY;
    }

    public void read(CompoundTag tag, Provider provider, boolean clientPacket) {
        if (clientPacket || !tag.contains(COMPOUND_KEY_PENDING_GAS)) {
            return;
        }

        Tag saved = tag.get(COMPOUND_KEY_PENDING_GAS);
        if (saved instanceof ListTag) {
            contents = BalloonContents.MIXED_CODEC.parse(provider.createSerializationContext(NbtOps.INSTANCE), saved).ifError(error -> CCBAPI.LOGGER.error("Failed to deserialize pending balloon mixture; clearing pending cargo: {}", error.message())).result().orElse(BalloonContents.EMPTY);
            return;
        }

        if (saved != null && !(saved instanceof CompoundTag single && single.isEmpty())) {
            contents = GasStack.parse(provider, saved).map(gas -> new BalloonContents(List.of(gas))).orElse(BalloonContents.EMPTY);
            return;
        }

        clear();
    }

    public void write(CompoundTag tag, Provider provider, boolean clientPacket) {
        if (clientPacket) {
            return;
        }

        if (contents.isMixed()) {
            tag.put(COMPOUND_KEY_PENDING_GAS, BalloonContents.MIXED_CODEC.encodeStart(provider.createSerializationContext(NbtOps.INSTANCE), contents).getOrThrow());
            return;
        }

        tag.put(COMPOUND_KEY_PENDING_GAS, contents.singleGas().saveOptional(provider));
    }
}
