package net.ty.createcraftedbeginning.content.breezes.breezechamber;

import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.simibubi.create.foundation.fluid.SmartFluidTank;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.Tags.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.chamberstates.BaseChamberState;
import net.ty.createcraftedbeginning.foundation.BoundedMath;
import net.ty.createcraftedbeginning.foundation.transaction.ResourceTransaction;
import net.ty.createcraftedbeginning.recipe.CCBRecipeReloads;
import net.ty.createcraftedbeginning.recipe.CCBRecipeReloads.Generation;
import net.ty.createcraftedbeginning.recipe.WindChargingFluidIndex.Effect;
import net.ty.createcraftedbeginning.recipe.WindChargingRecipe.WindChargingAction;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class BreezeChamberFluidTank extends SmartFluidTankBehaviour {
    private static final int EFFECT_INTERVAL = 10;
    private final BreezeChamberBlockEntity chamber;
    private @Nullable Generation generation;
    private FluidStack cachedFluid = FluidStack.EMPTY;
    private Effect cachedEffect = Effect.NONE;
    private long nextEffectTick;

    BreezeChamberFluidTank(BreezeChamberBlockEntity chamber, int capacity) {
        super(INPUT, chamber, 1, capacity, false);
        this.chamber = chamber;
        capability = new InternalFluidHandler(new IFluidHandler[]{getPrimaryHandler()}, false) {
            @Override
            public int fill(FluidStack resource, FluidAction action) {
                SmartFluidTank tank = getPrimaryHandler();
                if (tank.getFluidAmount() >= tank.getCapacity()) {
                    return 0;
                }

                return super.fill(resource, action);
            }
        };
    }

    Effect getEffect(Level level) {
        FluidStack fluid = getPrimaryHandler().getFluid();
        if (fluid.isEmpty()) {
            return Effect.NONE;
        }

        Generation current = CCBRecipeReloads.getGeneration(level.getRecipeManager());
        if (generation != current || !FluidStack.isSameFluidSameComponents(cachedFluid, fluid)) {
            cachedEffect = current.windChargingFluids(level).resolve(fluid);
            cachedFluid = fluid.copyWithAmount(1);
            generation = current;
        }

        return cachedEffect;
    }

    void feed(Level level) {
        SmartFluidTank tank = getPrimaryHandler();
        if (tank.isEmpty() || chamber.isCreative()) {
            return;
        }

        Effect effect = getEffect(level);
        if (effect.amount() <= 0 || tank.getFluidAmount() < effect.amount()) {
            return;
        }

        int remaining = chamber.getWindRemainingTime();
        int batches;
        long updated;
        if (effect.action() == WindChargingAction.CLEAR_ILL) {
            if (remaining >= 0) {
                return;
            }

            batches = 1;
            updated = 0;
        }
        else {
            int capacity = BreezeChamberBlockEntity.getMaxWindCapacity();
            long delta = BoundedMath.clampMagnitude(effect.time(), capacity);
            long available = capacity - Long.signum(delta) * (long) remaining;
            batches = (int) Math.min(tank.getFluidAmount() / effect.amount(), available / Math.abs(delta));
            if (batches <= 0) {
                return;
            }

            updated = remaining + batches * delta;
        }

        FluidStack request = tank.getFluid().copyWithAmount(batches * effect.amount());
        ResourceTransaction drain = new ResourceTransaction().add(ResourceTransaction.participant(
                () -> FluidStack.matches(request, tank.drain(request, FluidAction.SIMULATE)),
                () -> tank.getFluid().copy(),
                () -> FluidStack.matches(request, tank.drain(request, FluidAction.EXECUTE)),
                tank::setFluid));
        if (!drain.commit()) {
            return;
        }

        BaseChamberState.applyRemainingTime(chamber, updated);
        if (effect.action() == WindChargingAction.CLEAR_ILL && request.is(Fluids.MILK)) {
            chamber.getAdvancementBehaviour().awardPlayer(CCBAdvancements.IS_THIS_EVEN_SCIENTIFIC);
        }

        long gameTime = level.getGameTime();
        if (gameTime < nextEffectTick) {
            return;
        }

        boolean negative = effect.time() < 0;
        chamber.playSound(negative);
        chamber.spawnParticleBurst(negative);
        nextEffectTick = gameTime + EFFECT_INTERVAL;
    }
}
