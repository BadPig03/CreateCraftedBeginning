package net.ty.createcraftedbeginning.content.airtights.weatherflares.projectile;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.api.weatherflares.WeatherFlareQueries;
import net.ty.createcraftedbeginning.foundation.NbtValues;
import net.ty.createcraftedbeginning.registry.CCBItems;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record WeatherFlareProjectileSerialization(ItemStack item, int lifeTime, double startY, boolean copied, boolean recovering) {
    private static final String COMPOUND_KEY_ITEM = "Item";
    private static final String COMPOUND_KEY_LIFE_TIME = "LifeTime";
    private static final String COMPOUND_KEY_START_Y = "StartY";
    private static final String COMPOUND_KEY_COPIED = "Copied";
    private static final String COMPOUND_KEY_RECOVERING = "Recovering";
    private static final String COMPOUND_KEY_LEFT_OWNER = "LeftOwner";
    private static final String COMPOUND_KEY_HAS_BEEN_SHOT = "HasBeenShot";
    private static final String COMPOUND_KEY_ACCELERATION = "acceleration_power";

    static ItemStack createDefaultItem() {
        return new ItemStack(CCBItems.SUNNY_FLARE.asItem());
    }

    static WeatherFlareProjectileSerialization readDisk(CompoundTag tag, Provider registries, WeatherFlareProjectileSerialization current) {
        ItemStack item;
        if (tag.contains(COMPOUND_KEY_ITEM, Tag.TAG_COMPOUND)) {
            item = singleFlare(ItemStack.parseOptional(registries, tag.getCompound(COMPOUND_KEY_ITEM)));
        }
        else {
            item = createDefaultItem();
        }
        int lifeTime = Mth.clamp(NbtValues.getIntOrDefault(tag, COMPOUND_KEY_LIFE_TIME, current.lifeTime), 0, WeatherFlareProjectileEntity.MAX_LIFE_TIME);
        double startY = NbtValues.getDoubleOrDefault(tag, COMPOUND_KEY_START_Y, current.startY);
        if (!Double.isFinite(startY)) {
            startY = current.startY;
        }
        return new WeatherFlareProjectileSerialization(item, lifeTime, startY, NbtValues.getBooleanOrDefault(tag, COMPOUND_KEY_COPIED, current.copied), NbtValues.getBooleanOrDefault(tag, COMPOUND_KEY_RECOVERING, current.recovering));
    }

    static WeatherFlareProjectileSerialization readSpawn(RegistryFriendlyByteBuf buffer, CompoundTag flight) {
        flight.putBoolean(COMPOUND_KEY_LEFT_OWNER, buffer.readBoolean());
        flight.putBoolean(COMPOUND_KEY_HAS_BEEN_SHOT, buffer.readBoolean());
        flight.putDouble(COMPOUND_KEY_ACCELERATION, buffer.readDouble());
        return new WeatherFlareProjectileSerialization(singleFlare(ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer)), buffer.readVarInt(), buffer.readDouble(), buffer.readBoolean(), buffer.readBoolean());
    }

    private static ItemStack singleFlare(ItemStack item) {
        if (!WeatherFlareQueries.isValidFlare(item)) {
            return ItemStack.EMPTY;
        }

        item.setCount(1);
        return item;
    }

    void writeDisk(CompoundTag tag, Provider registries) {
        tag.put(COMPOUND_KEY_ITEM, item.saveOptional(registries));
        tag.putInt(COMPOUND_KEY_LIFE_TIME, lifeTime);
        tag.putDouble(COMPOUND_KEY_START_Y, startY);
        tag.putBoolean(COMPOUND_KEY_COPIED, copied);
        tag.putBoolean(COMPOUND_KEY_RECOVERING, recovering);
    }

    void writeSpawn(RegistryFriendlyByteBuf buffer, CompoundTag flight) {
        buffer.writeBoolean(flight.getBoolean(COMPOUND_KEY_LEFT_OWNER));
        buffer.writeBoolean(flight.getBoolean(COMPOUND_KEY_HAS_BEEN_SHOT));
        buffer.writeDouble(flight.getDouble(COMPOUND_KEY_ACCELERATION));
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, item);
        buffer.writeVarInt(lifeTime);
        buffer.writeDouble(startY);
        buffer.writeBoolean(copied);
        buffer.writeBoolean(recovering);
    }
}
