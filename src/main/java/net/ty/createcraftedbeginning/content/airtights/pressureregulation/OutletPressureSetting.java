package net.ty.createcraftedbeginning.content.airtights.pressureregulation;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.Tags.Items;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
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
    private static final long PA_PER_STEP = GasPressure.REFERENCE_PRESSURE_PA / STEPS_PER_ATMOSPHERE;
    private static final long MAX_OUTLET_SET_PRESSURE_PA = MAX_OUTLET_SET_PRESSURE_STEPS * PA_PER_STEP;

    private static final String COMPOUND_KEY_OUTLET_SET_PRESSURE = "OutletSetPressure";

    public OutletPressureSetting(SmartBlockEntity owner) {
        super(CCBLang.translateDirect("gui.airtight_regulator_pump.outlet_set_pressure_scroll"), owner, new OutletPressureValueBox());
        between(0, MAX_OUTLET_SET_PRESSURE_STEPS);
        withCallback(step -> {
            if (!(getWorld() instanceof ServerLevel server)) {
                return;
            }

            SegmentGasNetworkRuntime.deviceControlChanged(server, getPos());
        });
        withFormatter(OutletPressureSetting::formatPressureStep);
        value = DEFAULT_OUTLET_SET_PRESSURE_STEPS;
    }

    private static String formatPressureStep(int pressureStep) {
        double pressureAtm = (double) Mth.clamp(pressureStep, 0, MAX_OUTLET_SET_PRESSURE_STEPS) / STEPS_PER_ATMOSPHERE;
        return String.format(Locale.ROOT, "%.1f", pressureAtm);
    }

    private static int pressureStepForPa(long pressurePa) {
        long clampedPa = Mth.clamp(pressurePa, GasPressure.VACUUM_PA, MAX_OUTLET_SET_PRESSURE_PA);
        return (int) ((clampedPa + PA_PER_STEP / 2) / PA_PER_STEP);
    }

    @Override
    public String getClipboardKey() {
        return COMPOUND_KEY_OUTLET_SET_PRESSURE;
    }

    @Override
    public boolean mayInteract(Player player) {
        return !(player instanceof FakePlayer) || !player.getMainHandItem().is(Items.TOOLS_WRENCH);
    }

    @Override
    public ValueSettingsBoard createBoard(Player player, BlockHitResult hitResult) {
        return new ValueSettingsBoard(label, max, STEPS_PER_ATMOSPHERE, List.of(CCBLang.text("atm").component()), new ValueSettingsFormatter(settings -> CCBLang.text(formatPressureStep(settings.value())).component()));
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
        return Mth.clamp(value, 0, MAX_OUTLET_SET_PRESSURE_STEPS) * PA_PER_STEP;
    }

    public void setPressurePa(long pressurePa) {
        setValue(pressureStepForPa(pressurePa));
    }
}
