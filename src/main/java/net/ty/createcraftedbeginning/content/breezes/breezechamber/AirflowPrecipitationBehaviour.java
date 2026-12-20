package net.ty.createcraftedbeginning.content.breezes.breezechamber;

import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.airtightbasin.AirtightBasinBlockEntity;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.BreezeChamberBlock.WindLevel;
import net.ty.createcraftedbeginning.recipe.AirflowPrecipitationLookup;
import net.ty.createcraftedbeginning.recipe.AirflowPrecipitationLookup.PrecipitationBatch;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirflowPrecipitationBehaviour extends BlockEntityBehaviour {
    private static final BehaviourType<AirflowPrecipitationBehaviour> TYPE = new BehaviourType<>();
    private static final String COMPOUND_KEY_PRECIPITATION = "AirflowPrecipitation";
    private static final String COMPOUND_KEY_PROGRESS = "Progress";
    private static final String COMPOUND_KEY_BATCH = "Batch";
    private static final String COMPOUND_KEY_GAS = "Gas";
    private static final String COMPOUND_KEY_RECIPE = "Recipe";
    private static final String COMPOUND_KEY_AMOUNT = "Amount";
    private static final String COMPOUND_KEY_DURATION = "Duration";
    private static final String COMPOUND_KEY_PRODUCT = "Product";
    private static final String COMPOUND_KEY_STACK = "Stack";
    private static final String COMPOUND_KEY_CHANCE = "Chance";
    private static final String COMPOUND_KEY_ITEMS = "Items";
    private static final String COMPOUND_KEY_FLUIDS = "Fluids";
    private static final String COMPOUND_KEY_ROLLED_ITEMS = "RolledItems";

    private final BreezeChamberBlockEntity chamber;
    @Nullable
    private List<ItemStack> rolledItems;
    @Nullable
    private PrecipitationBatch active;
    private GasStack activeGas = GasStack.EMPTY;
    private CompoundTag signature = new CompoundTag();
    private int progress;

    AirflowPrecipitationBehaviour(BreezeChamberBlockEntity chamber) {
        super(chamber);
        this.chamber = chamber;
    }

    @Nullable
    private static PrecipitationBatch selectBatch(@Nullable FilteringBehaviour filter, List<PrecipitationBatch> candidates) {
        if (filter == null) {
            return null;
        }

        boolean unfiltered = filter.getFilter().isEmpty();
        for (PrecipitationBatch candidate : candidates) {
            if (!candidate.hasItem() && !candidate.hasFluid()) {
                if (unfiltered) {
                    return null;
                }

                continue;
            }

            if (unfiltered || (candidate.hasItem() ? filter.test(candidate.itemStack()) : filter.test(candidate.fluidStack()))) {
                return candidate;
            }
        }
        return null;
    }

    private static CompoundTag batchSignature(Provider provider, GasStack gas, PrecipitationBatch batch) {
        CompoundTag key = new CompoundTag();
        key.put(COMPOUND_KEY_GAS, gas.copyWithAmount(1).saveOptional(provider));
        key.putString(COMPOUND_KEY_RECIPE, batch.recipeId().toString());
        key.putLong(COMPOUND_KEY_AMOUNT, batch.gasAmount());
        key.putInt(COMPOUND_KEY_DURATION, batch.ticks());
        key.put(COMPOUND_KEY_PRODUCT, productSignature(provider, batch));
        return key;
    }

    private static Tag productSignature(Provider provider, PrecipitationBatch batch) {
        List<FluidStack> fluids = batch.fluids();
        if (fluids.isEmpty() && batch.items().size() == 1 && batch.items().getFirst().getChance() == 1) {
            return batch.itemStack().save(provider);
        }

        if (!batch.hasItem() && fluids.size() == 1) {
            return fluids.getFirst().save(provider);
        }

        CompoundTag products = new CompoundTag();
        ListTag items = new ListTag();
        for (ProcessingOutput output : batch.items()) {
            CompoundTag entry = new CompoundTag();
            entry.put(COMPOUND_KEY_STACK, output.getStack().save(provider));
            entry.putFloat(COMPOUND_KEY_CHANCE, output.getChance());
            items.add(entry);
        }
        ListTag liquids = new ListTag();
        fluids.forEach(fluid -> liquids.add(fluid.save(provider)));
        products.put(COMPOUND_KEY_ITEMS, items);
        products.put(COMPOUND_KEY_FLUIDS, liquids);
        return products;
    }

    @Override
    public BehaviourType<?> getType() {
        return TYPE;
    }

    @Override
    public void tick() {
        if (!(chamber.getLevel() instanceof ServerLevel level)) {
            return;
        }

        boolean gale = chamber.getChamberStateInternal().getWindLevel() == WindLevel.GALE;
        if (!gale && progress == 0) {
            return;
        }

        if (!(level.getBlockEntity(chamber.getBlockPos().below()) instanceof AirtightBasinBlockEntity basin)) {
            clearBatch();
            return;
        }

        GasStack gas = basin.findGasPortHandler().getGasInTank(0);
        List<PrecipitationBatch> candidates = AirflowPrecipitationLookup.findCandidates(level, gas);
        PrecipitationBatch batch = runningBatch(level.registryAccess(), gas, candidates);
        if (!gale || !basin.canContinueProcessing()) {
            return;
        }

        if (batch == null) {
            batch = selectBatch(basin.getFilter(), candidates);
        }
        if (batch == null || gas.getAmount() < batch.gasAmount()) {
            return;
        }

        if (progress == 0) {
            signature = batchSignature(level.registryAccess(), gas, batch);
            active = batch;
            activeGas = gas.copyWithAmount(1);
        }
        if (progress < batch.ticks()) {
            progress++;
            chamber.setChanged();
        }
        if (progress < batch.ticks()) {
            return;
        }

        if (rolledItems == null) {
            rolledItems = batch.items().stream().map(output -> output.rollOutput(level.random)).filter(stack -> !stack.isEmpty()).toList();
            chamber.setChanged();
        }
        if (!basin.finishPrecipitation(gas.copyWithAmount(batch.gasAmount()), rolledItems, batch.fluids())) {
            return;
        }

        clearBatch();
        chamber.getAdvancementBehaviour().awardPlayer(CCBAdvancements.BYPRODUCT_RECOVERY);
    }

    @Override
    public void write(CompoundTag tag, Provider provider, boolean clientPacket) {
        if (clientPacket || progress == 0) {
            return;
        }

        CompoundTag data = new CompoundTag();
        data.putInt(COMPOUND_KEY_PROGRESS, progress);
        data.put(COMPOUND_KEY_BATCH, signature.copy());
        if (rolledItems != null) {
            ListTag items = new ListTag();
            rolledItems.forEach(stack -> items.add(stack.save(provider)));
            data.put(COMPOUND_KEY_ROLLED_ITEMS, items);
        }
        tag.put(COMPOUND_KEY_PRECIPITATION, data);
    }

    @Override
    public void read(CompoundTag tag, Provider provider, boolean clientPacket) {
        if (clientPacket) {
            return;
        }

        CompoundTag data = tag.getCompound(COMPOUND_KEY_PRECIPITATION);
        progress = Math.max(0, data.getInt(COMPOUND_KEY_PROGRESS));
        signature = data.getCompound(COMPOUND_KEY_BATCH).copy();
        rolledItems = null;
        if (data.contains(COMPOUND_KEY_ROLLED_ITEMS, Tag.TAG_LIST)) {
            ListTag savedItems = data.getList(COMPOUND_KEY_ROLLED_ITEMS, Tag.TAG_COMPOUND);
            rolledItems = savedItems.stream().flatMap(saved -> ItemStack.parse(provider, saved).stream()).toList();
            if (rolledItems.size() != savedItems.size()) {
                progress = 0;
                signature = new CompoundTag();
                rolledItems = null;
            }
        }
        active = null;
        activeGas = GasStack.EMPTY;
    }

    @Nullable
    private PrecipitationBatch runningBatch(Provider provider, GasStack gas, List<PrecipitationBatch> candidates) {
        if (progress == 0) {
            return null;
        }

        String recipeId = signature.getString(COMPOUND_KEY_RECIPE);
        for (PrecipitationBatch candidate : candidates) {
            if (candidate == active && GasStack.isSameGasSameComponents(activeGas, gas)) {
                return candidate;
            }

            if (candidate.recipeId().toString().equals(recipeId) && batchSignature(provider, gas, candidate).equals(signature)) {
                active = candidate;
                activeGas = gas.copyWithAmount(1);
                return candidate;
            }
        }
        clearBatch();
        return null;
    }

    private void clearBatch() {
        rolledItems = null;
        if (progress != 0) {
            progress = 0;
            chamber.setChanged();
        }
        if (active == null && signature.isEmpty()) {
            return;
        }

        active = null;
        activeGas = GasStack.EMPTY;
        signature = new CompoundTag();
    }
}
