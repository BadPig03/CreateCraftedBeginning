package net.ty.createcraftedbeginning.content.fluids.brimstone;

import com.tterrag.registrate.builders.FluidBuilder.FluidTypeFactory;
import net.createmod.catnip.theme.Color;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.fluids.SolidRenderedPlaceableFluidType;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Supplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class BrimstoneFluidType extends SolidRenderedPlaceableFluidType {
    private static final double LIVING_HORIZONTAL_MULTIPLIER = 0.25;
    private static final double LIVING_VERTICAL_MULTIPLIER = 0.75;
    private static final double ITEM_HORIZONTAL_MULTIPLIER = 0.8;
    private static final double ITEM_BUOYANCY_SPEED_THRESHOLD = 0.06;
    private static final double ITEM_VERTICAL_ACCELERATION = 5.0E-4;

    private BrimstoneFluidType(Properties properties, ResourceLocation stillTexture, ResourceLocation flowingTexture, int fogColor, Supplier<Float> fogDistance) {
        super(properties, stillTexture, flowingTexture, new Color(fogColor, false).asVectorF(), fogDistance);
    }

    public static FluidTypeFactory create(int fogColor, Supplier<Float> fogDistance) {
        return (properties, stillTexture, flowingTexture) -> new BrimstoneFluidType(properties, stillTexture, flowingTexture, fogColor, fogDistance);
    }

    @Override
    public boolean move(FluidState state, LivingEntity entity, Vec3 movementVector, double gravity) {
        entity.setDeltaMovement(entity.getDeltaMovement().multiply(LIVING_HORIZONTAL_MULTIPLIER, LIVING_VERTICAL_MULTIPLIER, LIVING_HORIZONTAL_MULTIPLIER));
        return false;
    }

    @Override
    public void setItemMovement(ItemEntity entity) {
        Vec3 movement = entity.getDeltaMovement();
        double verticalSpeed = movement.y + (movement.y < ITEM_BUOYANCY_SPEED_THRESHOLD ? ITEM_VERTICAL_ACCELERATION : 0);
        entity.setDeltaMovement(movement.x * ITEM_HORIZONTAL_MULTIPLIER, verticalSpeed, movement.z * ITEM_HORIZONTAL_MULTIPLIER);
    }
}
