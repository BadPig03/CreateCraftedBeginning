package net.ty.createcraftedbeginning.content.airtights.teslaturbine;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.airtights.schematic.AirtightSchematicPlacement;
import net.ty.createcraftedbeginning.platform.client.ClientRenderBridge;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class TeslaTurbineBlockItem extends BlockItem {
    public TeslaTurbineBlockItem(Block block, Properties properties) {
        super(block, properties.rarity(Rarity.UNCOMMON));
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        InteractionResult placementResult = placeAndRecordPayment(context);
        if (placementResult != InteractionResult.FAIL || !(getBlock() instanceof TeslaTurbineBlock turbineBlock)) {
            return placementResult;
        }

        Axis turbineAxis = turbineBlock.getAxisForPlacement(context);
        Direction clickedFace = context.getClickedFace();
        BlockPlaceContext placementContext = context;
        if (clickedFace.getAxis() != turbineAxis && AirtightSchematicPlacement.isAccessible(context.getLevel(), context.getClickedPos().relative(clickedFace))) {
            placementContext = BlockPlaceContext.at(context, context.getClickedPos().relative(clickedFace), clickedFace);
            placementResult = placeAndRecordPayment(placementContext);
        }
        if (placementResult != InteractionResult.FAIL || !context.getLevel().isClientSide()) {
            return placementResult;
        }

        Axis placementAxis = turbineBlock.getAxisForPlacement(placementContext);
        BlockPos placementPos = placementContext.getClickedPos();
        Vec3 axisDeflation = Vec3.atLowerCornerOf(Direction.get(AxisDirection.POSITIVE, placementAxis).getNormal());
        AABB bounds = new AABB(placementPos).inflate(1).deflate(axisDeflation.x, axisDeflation.y, axisDeflation.z);
        ClientRenderBridge.showPlacementBounds(placementContext, "tesla_turbine", placementPos, bounds);
        return placementResult;
    }

    private InteractionResult placeAndRecordPayment(BlockPlaceContext context) {
        if (!AirtightSchematicPlacement.isAccessible(context.getLevel(), context.getClickedPos())) {
            return InteractionResult.FAIL;
        }
        if (context.getLevel().isClientSide) {
            return super.place(context);
        }

        ItemStack held = context.getItemInHand();
        int initialCount = held.getCount();
        ItemStack payment = held.copyWithCount(1);
        InteractionResult result = super.place(context);
        if (result.consumesAction() && initialCount - held.getCount() == 1 && context.getLevel().getBlockEntity(context.getClickedPos()) instanceof TeslaTurbineBlockEntity turbine) {
            turbine.recordPayment(payment);
        }
        return result;
    }
}
