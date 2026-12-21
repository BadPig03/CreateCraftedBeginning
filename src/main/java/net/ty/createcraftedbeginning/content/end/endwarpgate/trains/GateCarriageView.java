package net.ty.createcraftedbeginning.content.end.endwarpgate.trains;

import com.simibubi.create.content.trains.entity.CarriageContraption;
import com.simibubi.create.content.trains.entity.CarriageContraption.CarriageClientContraption;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.BooleanSupplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@OnlyIn(Dist.CLIENT)
public final class GateCarriageView extends CarriageClientContraption {
    private final CarriageContraption carriage;
    private final BooleanSupplier endGateSeam;

    public GateCarriageView(CarriageContraption carriage, BooleanSupplier endGateSeam) {
        carriage.super(carriage);
        this.carriage = carriage;
        this.endGateSeam = endGateSeam;
    }

    @Override
    public RenderedBlocks getRenderedBlocks() {
        RenderedBlocks blocks = super.getRenderedBlocks();
        if (carriage.notInPortal() || !endGateSeam.getAsBoolean()) {
            return blocks;
        }

        return new RenderedBlocks(pos -> {
            BlockState state = blocks.lookup().apply(pos);
            if (state.is(Blocks.PURPLE_STAINED_GLASS) && carriage.atSeam(pos)) {
                return Blocks.CYAN_STAINED_GLASS.defaultBlockState();
            }

            return state;
        }, blocks.positions());
    }
}
