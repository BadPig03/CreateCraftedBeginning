package net.ty.createcraftedbeginning.content.airtights.airtightpump;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.gas.atmosphere.AtmosphereStateResolver;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import net.ty.createcraftedbeginning.gas.network.GasConnectionResolver;
import net.ty.createcraftedbeginning.gas.network.GasNetworkChunks;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import net.ty.createcraftedbeginning.registry.gas.CCBGases;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightPumpAdvancements extends CCBAdvancementBehaviour {
    private static final long NO_PRESSURE_READING = -1;
    private final AbstractAirtightPumpBlockEntity pump;

    AirtightPumpAdvancements(AbstractAirtightPumpBlockEntity pump) {
        super(pump, CCBAdvancements.TAKE_A_DEEP_BREATH, CCBAdvancements.GASEOUS_VARIATIONS);
        this.pump = pump;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(pump.getLevel() instanceof ServerLevel level) || pump.isVirtual()) {
            return;
        }

        Player owner = getPlayerAwaiting(CCBAdvancements.TAKE_A_DEEP_BREATH);
        if (owner == null || owner instanceof FakePlayer || owner.isSpectator() || !pump.canDrivePressureDifference() || pump.getBehaviour(GasTransportBehaviour.TYPE).getPendingFaces() != 0) {
            return;
        }

        Direction outlet = pump.getBlockState().getValue(BlockStateProperties.FACING);
        long inletPa = portPressurePa(level, outlet.getOpposite());
        if (inletPa < 0) {
            return;
        }

        long outletPa = portPressurePa(level, outlet);
        if (outletPa < 0 || inletPa == outletPa) {
            return;
        }

        awardPlayer(CCBAdvancements.TAKE_A_DEEP_BREATH);
    }

    void awardIntake(Gas gas) {
        if (gas != CCBGases.SPORE_AIR.get()) {
            return;
        }

        Player owner = getPlayer();
        if (owner == null || owner instanceof FakePlayer || owner.isSpectator()) {
            return;
        }

        awardPlayer(CCBAdvancements.GASEOUS_VARIATIONS);
    }

    private long portPressurePa(ServerLevel level, Direction side) {
        BlockPos pos = pump.getBlockPos();
        BlockPos adjacent = pos.relative(side);
        if (!GasNetworkChunks.isLoaded(level, adjacent)) {
            return NO_PRESSURE_READING;
        }

        long pressurePa = SegmentGasNetworkRuntime.pressurePaAt(level, adjacent, side.getOpposite());
        if (pressurePa >= 0) {
            return pressurePa;
        }

        if (!GasConnectionResolver.resolveAdjacentConnection(level, pos, side).isAtmospheric() || !GasNetworkChunks.isLoaded(level, SubLevelBridge.resolve(level, adjacent).blockPos())) {
            return NO_PRESSURE_READING;
        }

        return AtmosphereStateResolver.resolvePressurePa(level, adjacent);
    }
}
