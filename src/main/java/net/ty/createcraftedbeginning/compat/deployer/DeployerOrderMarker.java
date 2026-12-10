package net.ty.createcraftedbeginning.compat.deployer;

import com.mojang.serialization.Codec;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.compat.CCBCompatMods;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class DeployerOrderMarker {
    private static final String COMPOUND_KEY_INDEX = "index";
    private static final String COMPOUND_KEY_IS_FINAL = "is_final";
    private static final @Nullable DataComponentType<?> ORDER_STOCK_TYPE_DATA = BuiltInRegistries.DATA_COMPONENT_TYPE.get(CCBCompatMods.DEPLOYER.asResource("order_stock_type_data"));
    private static final CompoundTag DEFAULT_MARKER = new CompoundTag();

    static {
        DEFAULT_MARKER.putInt(COMPOUND_KEY_INDEX, 0);
        DEFAULT_MARKER.putBoolean(COMPOUND_KEY_IS_FINAL, true);
    }

    private DeployerOrderMarker() {
    }

    public static <T> boolean isDefault(ItemStack box, DataComponentType<T> type) {
        if (type != ORDER_STOCK_TYPE_DATA) {
            return false;
        }

        T marker = box.get(type);
        Codec<T> codec = type.codec();
        return marker != null && codec != null && codec.encodeStart(NbtOps.INSTANCE, marker).result().filter(DEFAULT_MARKER::equals).isPresent();
    }
}
