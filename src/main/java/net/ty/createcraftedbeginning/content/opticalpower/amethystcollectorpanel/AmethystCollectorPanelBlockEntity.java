package net.ty.createcraftedbeginning.content.opticalpower.amethystcollectorpanel;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.api.equipment.goggles.IHaveHoveringInformation;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.advancement.PendingPlacementAdvancement;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.opticalpower.amethystcollectorpanel.AmethystCollectorPanelGeometry.ShapeSnapshot;
import net.ty.createcraftedbeginning.content.opticalpower.amethystcollectorpanel.AmethystCollectorPanelOutput.Limitation;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import net.ty.createcraftedbeginning.registry.CCBAttachmentTypes;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AmethystCollectorPanelBlockEntity extends BlockEntity implements IHaveGoggleInformation, IHaveHoveringInformation {
    private static final long TOOLTIP_RETRY_DELAY_NS = 1000000000L;
    final PendingPlacementAdvancement placementAdvancement = new PendingPlacementAdvancement(this::awardPlacement);
    private @Nullable ShapeSnapshot shapeSnapshot;
    private long tooltipRetryAtNs = Long.MIN_VALUE;

    public AmethystCollectorPanelBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return addToGoggleTooltip(tooltip, getTooltipOutput());
    }

    @Override
    public boolean addToTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return addToTooltip(tooltip, getTooltipOutput());
    }

    @Internal
    public boolean addToGoggleTooltip(List<Component> tooltip, @Nullable AmethystCollectorPanelOutput output) {
        if (output == null) {
            return false;
        }

        AmethystCollectorPanelTooltip.addToGoggleTooltip(tooltip, output);
        return true;
    }

    @Internal
    public boolean addToTooltip(List<Component> tooltip, @Nullable AmethystCollectorPanelOutput output) {
        return output != null && AmethystCollectorPanelTooltip.addToTooltip(tooltip, output);
    }

    @Internal
    public @Nullable AmethystCollectorPanelOutput getTooltipOutput() {
        Level level = getLevel();
        if (level == null || isRemoved()) {
            return null;
        }

        long retryAtNs = tooltipRetryAtNs;
        if (retryAtNs != Long.MIN_VALUE && System.nanoTime() - retryAtNs < 0) {
            return null;
        }

        try {
            AmethystCollectorPanelOutput output = getOutput();
            tooltipRetryAtNs = Long.MIN_VALUE;
            return output;
        }
        catch (RuntimeException failure) {
            if (retryAtNs == Long.MIN_VALUE) {
                CCBAPI.LOGGER.warn("Failed to sample the amethyst collector panel tooltip at {} in dimension '{}'; skipping the tooltip until the next retry.", worldPosition, level.dimension().location(), failure);
            }
            tooltipRetryAtNs = System.nanoTime() + TOOLTIP_RETRY_DELAY_NS;
            return null;
        }
    }

    AmethystCollectorPanelLayout getShapeLayout(ServerLevel level) {
        ShapeSnapshot previous = shapeSnapshot;
        if (previous != null && previous.matches(level)) {
            return previous.layout();
        }

        ShapeSnapshot current = AmethystCollectorPanelGeometry.scanGeometry(level, worldPosition).shapeSnapshot(worldPosition);
        shapeSnapshot = current;
        if (current == null) {
            return AmethystCollectorPanelLayout.SINGLE;
        }

        return current.layout();
    }

    @Nullable AmethystCollectorPanelOutput getOutput() {
        Level level = getLevel();
        if (level == null || isRemoved()) {
            return null;
        }

        if (level.isClientSide && !level.hasData(CCBAttachmentTypes.COLLECTOR_DAYLIGHT)) {
            return null;
        }

        AmethystCollectorPanelGeometry geometry = AmethystCollectorPanelGeometry.scanGeometry(level, worldPosition);
        AmethystCollectorPanelRectangle rectangle = geometry.activeRectangle();
        if (!geometry.topologyValid() || rectangle == null) {
            return new AmethystCollectorPanelOutput(0, Limitation.OVERSIZED);
        }

        return AmethystCollectorPanelPower.calculateOutput(level, rectangle);
    }

    private void awardPlacement(ServerLevel level, ServerPlayer player) {
        AmethystCollectorPanelGeometry geometry = AmethystCollectorPanelGeometry.scanGeometry(level, worldPosition);
        AmethystCollectorPanelRectangle rectangle = geometry.activeRectangle();
        int maxSide = AmethystCollectorPanelBlock.MAX_SIDE;
        if (!geometry.topologyValid() || rectangle == null || rectangle.width() != maxSide || rectangle.depth() != maxSide) {
            return;
        }

        CCBAdvancements.LET_THERE_BE_LIGHT.awardTo(player);
    }
}
