package net.ty.createcraftedbeginning.mixin.client.create;

import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock.PanelSlot;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock.PanelState;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock.PanelType;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelModel;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelData.Builder;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasFactoryGaugeBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.ParametersAreNonnullByDefault;

import java.util.EnumMap;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = FactoryPanelModel.class, remap = false)
public abstract class FactoryPanelModelMixin {
    @Unique private static final ModelProperty<EnumMap<PanelSlot, PanelType>> CCB_GAS_SLOTS = new ModelProperty<>();

    @SuppressWarnings("MethodMayBeStatic")
    @Inject(method = "gatherModelData", at = @At("RETURN"))
    private void ccb$gatherModelData(Builder builder, BlockAndTintGetter world, BlockPos pos, BlockState state, ModelData data, CallbackInfoReturnable<Builder> callback) {
        if (!(world.getBlockEntity(pos) instanceof FactoryPanelBlockEntity host)) {
            return;
        }

        EnumMap<PanelSlot, PanelType> slots = null;
        for (FactoryPanelBehaviour panel : host.panels.values()) {
            if (!(panel instanceof GasFactoryGaugeBehaviour gas) || !gas.isActive()) {
                continue;
            }

            if (slots == null) {
                slots = new EnumMap<>(PanelSlot.class);
            }
            slots.put(gas.slot, gas.isGasRestocker() ? PanelType.PACKAGER : PanelType.NETWORK);
        }

        if (slots == null) {
            return;
        }

        callback.getReturnValue().with(CCB_GAS_SLOTS, slots);
    }

    @SuppressWarnings("MethodMayBeStatic")
    @ModifyVariable(method = "addPanel", at = @At("STORE"), ordinal = 0)
    private PartialModel ccb$addPanel(PartialModel original, @Local(argsOnly = true) PanelSlot slot, @Local(argsOnly = true) PanelState state, @Local(argsOnly = true) ModelData data) {
        EnumMap<PanelSlot, PanelType> slots = data.get(CCB_GAS_SLOTS);
        if (slots == null) {
            return original;
        }

        PanelType type = slots.get(slot);
        if (type == null) {
            return original;
        }

        if (type == PanelType.NETWORK) {
            return switch (state) {
                case PASSIVE -> CCBPartialModels.GAS_FACTORY_GAUGE_PANEL;
                case ACTIVE -> CCBPartialModels.GAS_FACTORY_GAUGE_PANEL_WITH_BULB;
            };
        }

        return switch (state) {
            case PASSIVE -> CCBPartialModels.GAS_FACTORY_GAUGE_PANEL_RESTOCKER;
            case ACTIVE -> CCBPartialModels.GAS_FACTORY_GAUGE_PANEL_RESTOCKER_WITH_BULB;
        };
    }
}
