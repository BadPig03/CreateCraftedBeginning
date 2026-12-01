package net.ty.createcraftedbeginning.content.airtights.airtightfractionationtower;

import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.content.airtights.airtightfractionationtower.AirtightFractionationTowerStructure.AssemblyFailure;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Objects;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightFractionationTowerInstrumentPanelItem extends Item {
    public AirtightFractionationTowerInstrumentPanelItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.FAIL;
        }

        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        AssemblyFailure failure = AirtightFractionationTowerStructure.assemble(context, player);
        if (failure != null) {
            if (failure.failed()) {
                return InteractionResult.FAIL;
            }

            if (player instanceof ServerPlayer serverPlayer) {
                String reason = Objects.requireNonNull(failure.reason(), "Airtight fractionation tower assembly failure must provide a warning reason.");
                CatnipServices.NETWORK.sendToClient(serverPlayer, new AirtightFractionationTowerFailurePacket(failure.min(), failure.max(), reason));
            }
            return InteractionResult.FAIL;
        }

        if (!player.isCreative()) {
            AirtightFractionationTowerPlacement.consumePanel(context);
        }
        return InteractionResult.CONSUME;
    }
}
