package net.ty.createcraftedbeginning.content.airtights.balloon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.ty.createcraftedbeginning.api.gas.GasStack;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record BalloonContents(List<GasStack> gases) {
    public static final int MAX_TYPES = 10;
    public static final BalloonContents EMPTY = new BalloonContents(List.of());
    public static final Codec<BalloonContents> MIXED_CODEC = GasStack.CODEC.listOf(2, MAX_TYPES).comapFlatMap(BalloonContents::decode, BalloonContents::gases);
    public static final StreamCodec<RegistryFriendlyByteBuf, BalloonContents> MIXED_STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(MIXED_CODEC);

    public BalloonContents {
        if (gases.size() > MAX_TYPES) {
            throw new IllegalArgumentException("Balloon gas type count must be at most " + MAX_TYPES + "; got " + gases.size() + '.');
        }

        long total = 0;
        for (int index = 0; index < gases.size(); index++) {
            GasStack gas = gases.get(index);
            long amount = gas.getAmount();
            if (gas.isEmpty()) {
                throw new IllegalArgumentException("Balloon gas entry at index " + index + " must be non-empty; got an empty stack with " + amount + " GU.");
            }
            if (amount > Long.MAX_VALUE - total) {
                throw new IllegalArgumentException("Balloon gas amount at index " + index + " must not exceed " + (Long.MAX_VALUE - total) + " GU after " + total + " GU; got " + amount + " GU.");
            }

            total += amount;
            for (int previous = 0; previous < index; previous++) {
                if (GasStack.isSameGasSameComponents(gas, gases.get(previous))) {
                    throw new IllegalArgumentException("Balloon gas entries must have distinct gas types or components; indices " + previous + " and " + index + " match.");
                }
            }
        }
        gases = gases.stream().map(GasStack::copy).toList();
    }

    private static DataResult<BalloonContents> decode(List<GasStack> gases) {
        try {
            return DataResult.success(new BalloonContents(gases));
        }
        catch (IllegalArgumentException failure) {
            return DataResult.error(failure::getMessage);
        }
    }

    @Override
    public List<GasStack> gases() {
        return gases.stream().map(GasStack::copy).toList();
    }

    public boolean isEmpty() {
        return gases.isEmpty();
    }

    public boolean isMixed() {
        return gases.size() > 1;
    }

    public long amount() {
        long amount = 0;
        for (GasStack gas : gases) {
            amount += gas.getAmount();
        }
        return amount;
    }

    public GasStack singleGas() {
        if (gases.size() != 1) {
            return GasStack.EMPTY;
        }

        return gases.getFirst().copy();
    }

    public GasStack dominantGas() {
        GasStack dominant = GasStack.EMPTY;
        for (GasStack gas : gases) {
            if (gas.getAmount() <= dominant.getAmount()) {
                continue;
            }

            dominant = gas;
        }
        return dominant.copy();
    }
}
