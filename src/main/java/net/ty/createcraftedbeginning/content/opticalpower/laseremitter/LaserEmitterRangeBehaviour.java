package net.ty.createcraftedbeginning.content.opticalpower.laseremitter;

import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class LaserEmitterRangeBehaviour extends ScrollValueBehaviour {
    @Internal
    public static final String COMPOUND_KEY_LASER_RANGE = "LaserRange";
    private static final int MIN_RANGE = 1;
    private static final int RANGE_BOARD_INTERVAL = 8;
    private final LaserEmitterBlockEntity emitter;

    LaserEmitterRangeBehaviour(LaserEmitterBlockEntity emitter) {
        super(CCBLang.translateDirect("gui.laser_emitter.range"), emitter, new LaserEmitterRangeValueBox());
        this.emitter = emitter;
        between(MIN_RANGE, StraightLaserBeam.MAX_RANGE);
        withCallback(ignored -> emitter.beamRangeChanged());
        value = StraightLaserBeam.MAX_RANGE;
    }

    @Override
    public void write(CompoundTag compoundTag, Provider registries, boolean clientPacket) {
        compoundTag.putInt(COMPOUND_KEY_LASER_RANGE, value);
    }

    @Override
    public void read(CompoundTag compoundTag, Provider registries, boolean clientPacket) {
        int loaded = StraightLaserBeam.MAX_RANGE;
        if (compoundTag.contains(COMPOUND_KEY_LASER_RANGE)) {
            loaded = Math.clamp(compoundTag.getLong(COMPOUND_KEY_LASER_RANGE), MIN_RANGE, StraightLaserBeam.MAX_RANGE);
        }
        if (value == loaded) {
            return;
        }

        value = loaded;
        emitter.beamRangeChanged();
    }

    @Override
    public ValueSettingsBoard createBoard(Player player, BlockHitResult hitResult) {
        return new ValueSettingsBoard(label, StraightLaserBeam.MAX_RANGE - MIN_RANGE, RANGE_BOARD_INTERVAL, List.of(CCBLang.translateDirect("gui.laser_emitter.range_unit")), new ValueSettingsFormatter(settings -> CCBLang.number(settings.value() + MIN_RANGE).component()));
    }

    @Override
    public void setValueSettings(Player player, ValueSettings settings, boolean ctrlDown) {
        int range = Mth.clamp(settings.value(), 0, StraightLaserBeam.MAX_RANGE - MIN_RANGE) + MIN_RANGE;
        if (range == value) {
            return;
        }

        setValue(range);
        playFeedbackSound(this);
    }

    @Override
    public ValueSettings getValueSettings() {
        return new ValueSettings(0, value - MIN_RANGE);
    }
}
