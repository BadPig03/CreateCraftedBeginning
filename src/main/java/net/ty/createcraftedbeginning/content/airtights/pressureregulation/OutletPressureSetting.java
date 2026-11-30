package net.ty.createcraftedbeginning.content.airtights.pressureregulation;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.Tags.Items;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Locale;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class OutletPressureSetting extends ScrollValueBehaviour {
    private static final int STEPS_PER_ATMOSPHERE = 2;
    private static final int DEFAULT_OUTLET_SET_PRESSURE_STEPS = 8;
    private static final int MAX_OUTLET_SET_PRESSURE_STEPS = 32;

    private static final String COMPOUND_KEY_OUTLET_SET_PRESSURE = "OutletSetPressure";

    public OutletPressureSetting(SmartBlockEntity owner) {
        super(CCBLang.translateDirect("gui.airtight_regulator_pump.outlet_set_pressure_scroll"), owner, new OutletPressureValueBox());
        between(0, MAX_OUTLET_SET_PRESSURE_STEPS);
        withCallback(step -> {
            if (getWorld() instanceof ServerLevel server) {
                SegmentGasNetworkRuntime.deviceControlChanged(server, getPos());
            }
        });
        withFormatter(OutletPressureSetting::formatPressureStep);
        value = DEFAULT_OUTLET_SET_PRESSURE_STEPS;
    }

    private static long maxOutletSetPressurePa() {
        return pressurePaForUnclampedStep(MAX_OUTLET_SET_PRESSURE_STEPS);
    }

    private static MutableComponent formatPressureSetting(ValueSettings settings) {
        MutableComponent component = CCBLang.text(formatPressureStep(settings.value())).component();
        if (pressurePaForStep(settings.value()) > GasPressureLimits.SAFE_PRESSURE_PA) {
            component.withStyle(ChatFormatting.RED);
        }
        return component;
    }

    private static String formatPressureStep(int pressureStep) {
        double pressureAtm = (double) Mth.clamp(pressureStep, 0, MAX_OUTLET_SET_PRESSURE_STEPS) / STEPS_PER_ATMOSPHERE;
        return String.format(Locale.ROOT, "%.1f", pressureAtm);
    }

    private static int pressureStepForPa(long pressurePa) {
        double pressureAtm = (double) Mth.clamp(pressurePa, GasPressure.VACUUM_PA, maxOutletSetPressurePa()) / GasPressure.REFERENCE_PRESSURE_PA;
        return (int) Math.round(pressureAtm * STEPS_PER_ATMOSPHERE);
    }

    private static long pressurePaForStep(int pressureStep) {
        return pressurePaForUnclampedStep(Mth.clamp(pressureStep, 0, MAX_OUTLET_SET_PRESSURE_STEPS));
    }

    private static long pressurePaForUnclampedStep(int pressureStep) {
        return Math.round((double) Math.max(0, pressureStep) * GasPressure.REFERENCE_PRESSURE_PA / STEPS_PER_ATMOSPHERE);
    }

    @Override
    public boolean mayInteract(Player player) {
        return !(player instanceof FakePlayer) || !player.getMainHandItem().is(Items.TOOLS_WRENCH);
    }

    @Override
    public ValueSettingsBoard createBoard(Player player, BlockHitResult hitResult) {
        return new ValueSettingsBoard(label, max, 2, List.of(CCBLang.text("atm").component()), new ValueSettingsFormatter(OutletPressureSetting::formatPressureSetting));
    }

    @Override
    public void write(CompoundTag tag, Provider provider, boolean clientPacket) {
        super.write(tag, provider, clientPacket);
        tag.putLong(COMPOUND_KEY_OUTLET_SET_PRESSURE, pressurePa());
    }

    @Override
    public void read(CompoundTag tag, Provider provider, boolean clientPacket) {
        int previous = value;
        super.read(tag, provider, clientPacket);
        value = tag.contains(COMPOUND_KEY_OUTLET_SET_PRESSURE) ? pressureStepForPa(tag.getLong(COMPOUND_KEY_OUTLET_SET_PRESSURE)) : previous;
    }

    public long pressurePa() {
        return pressurePaForStep(value);
    }

    public void setPressurePa(long pressurePa) {
        setValue(pressureStepForPa(pressurePa));
    }
}
