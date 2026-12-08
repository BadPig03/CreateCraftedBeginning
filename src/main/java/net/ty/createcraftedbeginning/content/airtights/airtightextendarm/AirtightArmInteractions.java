package net.ty.createcraftedbeginning.content.airtights.airtightextendarm;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.ty.createcraftedbeginning.content.airtights.airtightextendarm.AirtightArmPower.InteractionRange;
import net.ty.createcraftedbeginning.content.airtights.airtightextendarm.AirtightArmPower.PowerUseResult;
import net.ty.createcraftedbeginning.gas.interaction.GasInteractionFeedback;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightArmInteractions {
    private static final int CALLBACK_GRACE_TICKS = 1;
    private static final Map<Player, Click> CLICKS = new WeakHashMap<>();

    private AirtightArmInteractions() {
    }

    static void begin(Player player) {
        finish(player);
        if (!AirtightArmPower.isHoldingArms(player)) {
            return;
        }

        CLICKS.put(player, new Click(player, true));
    }

    static void finish(Player player) {
        Click click = CLICKS.remove(player);
        if (click == null || click.receipt == null || click.receipt.result().paidRange() == 0) {
            return;
        }

        AirtightArmPower.refreshArmModifiers(player);
    }

    static void tick(Player player) {
        Click click = CLICKS.get(player);
        if (click == null || click.valid(player)) {
            return;
        }

        finish(player);
    }

    static @Nullable InteractionRange retainedRange(Player player) {
        Click click = CLICKS.get(player);
        if (click == null || !click.valid(player) || click.receipt == null || click.receipt.result().paidRange() == 0) {
            return null;
        }

        return click.receipt.range();
    }

    static boolean allowBlock(Player player, InteractionHand hand, BlockPos pos, boolean pickup) {
        Stage stage = Stage.block(hand, pickup);
        return use(player, pos.immutable(), new AABB(pos), InteractionRange.BLOCK, stage, () -> AirtightArmPower.tryUseBlockPower(player, pos, true));
    }

    static boolean allowEntity(Player player, InteractionHand hand, Entity target, boolean precise) {
        Stage stage = Stage.entity(hand, precise);
        return use(player, target.getUUID(), target.getBoundingBox(), InteractionRange.ENTITY, stage, () -> AirtightArmPower.tryUseEntityPower(player, target));
    }

    private static boolean use(Player player, Object target, AABB bounds, InteractionRange range, Stage stage, Supplier<PowerUseResult> charge) {
        Click click = CLICKS.get(player);
        if (click != null && !click.valid(player)) {
            finish(player);
            click = null;
        }
        if (click != null && click.receipt != null && click.receipt.continues(player, target, bounds, stage)) {
            PowerUseResult result = click.receipt.result();
            click.receipt = new Receipt(target, range, stage, result);
            return result.allowed();
        }

        if (click != null) {
            click.receipt = null;
        }

        PowerUseResult result = charge.get();
        if (result.paidRange() > 0 || !result.allowed()) {
            if (click == null) {
                click = new Click(player, false);
                CLICKS.put(player, click);
            }
            click.receipt = new Receipt(target, range, stage, result);
        }
        if (result.shouldWarn()) {
            GasInteractionFeedback.sendInsufficientEquipmentFuelWarning(player, result.attemptedGas());
        }
        return result.allowed();
    }

    private enum Stage {
        MAIN_PRECISE,
        MAIN_USE,
        MAIN_PICKUP,
        OFF_PRECISE,
        OFF_USE,
        OFF_PICKUP;

        private static Stage block(InteractionHand hand, boolean pickup) {
            if (hand == InteractionHand.MAIN_HAND) {
                if (pickup) {
                    return MAIN_PICKUP;
                }

                return MAIN_USE;
            }
            if (pickup) {
                return OFF_PICKUP;
            }

            return OFF_USE;
        }

        private static Stage entity(InteractionHand hand, boolean precise) {
            if (hand == InteractionHand.MAIN_HAND) {
                if (precise) {
                    return MAIN_PRECISE;
                }

                return MAIN_USE;
            }
            if (precise) {
                return OFF_PRECISE;
            }

            return OFF_USE;
        }
    }

    private static final class Click {
        private final WeakReference<Level> level;
        private final long startTick;
        private final boolean fromInput;
        private @Nullable Receipt receipt;

        private Click(Player player, boolean fromInput) {
            Level world = player.level();
            level = new WeakReference<>(world);
            startTick = world.getGameTime();
            this.fromInput = fromInput;
        }

        private boolean valid(Player player) {
            Level world = player.level();
            return level.get() == world && AirtightArmPower.isHoldingArms(player) && (fromInput || world.getGameTime() - startTick <= CALLBACK_GRACE_TICKS);
        }
    }

    private record Receipt(Object target, InteractionRange range, Stage stage, PowerUseResult result) {
        private boolean continues(Player player, Object nextTarget, AABB bounds, Stage nextStage) {
            if (nextStage.ordinal() <= stage.ordinal() || !target.equals(nextTarget)) {
                return false;
            }

            double reach = result.paidRange();
            return !result.allowed() || bounds.distanceToSqr(player.getEyePosition()) < reach * reach;
        }
    }
}
