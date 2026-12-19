package net.ty.createcraftedbeginning.content.airtights.steampiston;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.contraptions.bearing.WindmillBearingBlockEntity.RotationDirection;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlock;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineValueBox;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import com.simibubi.create.foundation.utility.CreateLang;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.content.airtights.airtighttank.AirtightTankBlockEntity;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class TankSteamEngineBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private final TankSteamEngineFuel fuel = new TankSteamEngineFuel(this::setChanged);
    @OnlyIn(Dist.CLIENT)
    private @Nullable TankSteamEngineMotion clientMotion;
    private CCBAdvancementBehaviour advancementBehaviour;
    private ScrollOptionBehaviour<RotationDirection> direction;

    public TankSteamEngineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        direction = new ScrollOptionBehaviour<>(RotationDirection.class, CreateLang.translateDirect("contraptions.windmill.rotation_direction"), this, new SteamEngineValueBox());
        direction.withCallback(ignored -> onDirectionChanged());
        behaviours.add(direction);
        advancementBehaviour = new CCBAdvancementBehaviour(this, CCBAdvancements.THERMAL_CYCLE);
        behaviours.add(advancementBehaviour);
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }

        if (level.isClientSide) {
            tickClientMotion(level);
            return;
        }

        BlockState state = getBlockState();
        BlockPos target = SteamEngineBlock.getShaftPos(state, worldPosition);
        if (!level.isLoaded(target)) {
            return;
        }

        BlockState shaft = level.getBlockState(target);
        if (!AllBlocks.SHAFT.has(shaft) || !SteamEngineBlock.isShaftValid(state, shaft)) {
            return;
        }

        level.setBlock(target, CCBBlocks.STEAM_DRIVE_SHAFT.get().withPropertiesOf(shaft), Block.UPDATE_ALL);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        BlockPos target = SteamEngineBlock.getShaftPos(getBlockState(), worldPosition);
        return level != null && level.isLoaded(target) && level.getBlockEntity(target) instanceof SteamDriveShaftBlockEntity shaft && shaft.isPoweredBy(worldPosition) && TankSteamEngineTooltip.addCapacity(tooltip);
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return super.createRenderBoundingBox().inflate(2);
    }

    @Override
    protected void write(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.write(compoundTag, provider, clientPacket);
        fuel.write(compoundTag);
    }

    @Override
    protected void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.read(compoundTag, provider, clientPacket);
        fuel.read(compoundTag);
    }

    void awardThermalCycle() {
        advancementBehaviour.awardPlayer(CCBAdvancements.THERMAL_CYCLE);
    }

    boolean consumeSteam(boolean wasDriving) {
        Direction facing = SteamEngineBlock.getFacing(getBlockState());
        BlockPos support = worldPosition.relative(facing.getOpposite());
        if (level == null || !level.isLoaded(support) || !(level.getBlockEntity(support) instanceof AirtightTankBlockEntity part)) {
            return false;
        }

        AirtightTankBlockEntity tank = part.getControllerBE();
        return tank != null && fuel.consumeForTick(tank.getTankInventory(), wasDriving);
    }

    void alignToShaft(Axis axis, int sign) {
        if (shaftDirection(axis) == sign) {
            return;
        }

        direction.setValue(1 - direction.getValue());
    }

    int shaftDirection(Axis shaftAxis) {
        BlockState state = getBlockState();
        Direction facing = SteamEngineBlock.getFacing(state);
        if (facing.getAxis() == Axis.Y) {
            facing = state.getValue(SteamEngineBlock.FACING);
        }

        int sign = shaftAxis == Axis.Y ? 1 : facing.getAxisDirection().getStep();
        if (shaftAxis == Axis.Z) {
            sign = -sign;
        }

        if (direction.get() == RotationDirection.COUNTER_CLOCKWISE) {
            return -sign;
        }

        return sign;
    }

    private void onDirectionChanged() {
        if (level == null || level.isClientSide) {
            return;
        }

        BlockState state = getBlockState();
        BlockPos target = SteamEngineBlock.getShaftPos(state, worldPosition);
        if (!level.isLoaded(target) || !(level.getBlockEntity(target) instanceof SteamDriveShaftBlockEntity shaft)) {
            return;
        }

        Axis axis = shaft.getBlockState().getValue(ShaftBlock.AXIS);
        if (SteamEngineBlock.getFacing(state).getAxis() == axis) {
            return;
        }

        shaft.requestDirection(axis, shaftDirection(axis));
    }

    @OnlyIn(Dist.CLIENT)
    private void tickClientMotion(Level level) {
        if (clientMotion == null) {
            clientMotion = new TankSteamEngineMotion();
        }

        clientMotion.tick(level, worldPosition, getBlockState());
    }
}
