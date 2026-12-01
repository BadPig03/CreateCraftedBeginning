package net.ty.createcraftedbeginning.content.airtights.gasfactorygauge;

import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock.PanelSlot;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import com.simibubi.create.foundation.advancement.AdvancementBehaviour;
import com.simibubi.create.foundation.advancement.AllAdvancements;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasFactoryGaugeAttachment.Detection;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.GasPackagerBlockEntity;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.EnumMap;
import java.util.List;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GasFactoryGaugeBlockEntity extends FactoryPanelBlockEntity {
    private final GasFactoryGaugeAttachment attachment;

    public GasFactoryGaugeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        attachment = new GasFactoryGaugeAttachment(this);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        panels = new EnumMap<>(PanelSlot.class);
        redraw = true;
        for (PanelSlot slot : PanelSlot.values()) {
            GasFactoryGaugeBehaviour behaviour = new GasFactoryGaugeBehaviour(this, slot);
            panels.put(slot, behaviour);
            behaviours.add(behaviour);
        }

        advancements = new AdvancementBehaviour(this, AllAdvancements.FACTORY_GAUGE);
        behaviours.add(advancements);
        behaviours.add(new CCBAdvancementBehaviour(this, CCBAdvancements.SMART_GAS_COLLECTION));
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level == null || level.isClientSide() || activePanels() == 0 || !(getBlockState().getBlock() instanceof GasFactoryGaugeBlock)) {
            return;
        }

        Detection detection = attachment.detectAttachedPackager();
        if (detection == Detection.UNAVAILABLE) {
            return;
        }

        boolean isPackagerAttached = detection == Detection.ATTACHED;
        if (restocker == isPackagerAttached) {
            return;
        }

        restocker = isPackagerAttached;
        redraw = true;
        sendData();
    }

    @Override
    @Nullable
    public GasPackagerBlockEntity getRestockedPackager() {
        if (!restocker) {
            return null;
        }

        return attachment.findAttachedPackager();
    }

    @Override
    public void destroy() {
        if (level == null) {
            destroyPanels();
            return;
        }

        WrenchRemoval.afterBlockRemoval(level, worldPosition, this::destroyPanels);
    }

    @Override
    public void remove() {
        if (level == null) {
            super.remove();
            return;
        }

        WrenchRemoval.afterBlockRemoval(level, worldPosition, super::remove);
    }

    @Override
    public boolean addPanel(PanelSlot slot, UUID frequency) {
        FactoryPanelBehaviour previous = panels.get(slot);
        if (previous == null || previous.isActive()) {
            return super.addPanel(slot, frequency);
        }

        GasFactoryGaugeBehaviour behaviour = new GasFactoryGaugeBehaviour(this, slot);
        removeBehaviour(previous.getType());
        panels.put(slot, behaviour);
        attachBehaviourLate(behaviour);
        return super.addPanel(slot, frequency);
    }

    private void destroyPanels() {
        forEachBehaviour(BlockEntityBehaviour::destroy);
        int panelCount = activePanels();
        if (panelCount <= 1 || level == null) {
            return;
        }

        Block.popResource(level, worldPosition, new ItemStack(CCBBlocks.GAS_FACTORY_GAUGE_BLOCK, panelCount - 1));
    }
}
