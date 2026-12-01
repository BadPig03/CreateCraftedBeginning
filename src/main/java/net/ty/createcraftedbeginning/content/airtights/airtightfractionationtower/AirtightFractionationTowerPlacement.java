package net.ty.createcraftedbeginning.content.airtights.airtightfractionationtower;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.Supplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class AirtightFractionationTowerPlacement {
    private static final ThreadLocal<AirtightFractionationTowerPlacement> CURRENT = new ThreadLocal<>();

    private final UseOnContext context;
    private @Nullable AirtightFractionationTowerAssembly assembly;
    private boolean charged;
    private boolean usingEventCount;

    private AirtightFractionationTowerPlacement(UseOnContext context) {
        this.context = context;
    }

    public static InteractionResult usePanel(UseOnContext context, Supplier<InteractionResult> place) {
        Level level = context.getLevel();
        boolean capturing = level.captureBlockSnapshots;
        boolean restoring = level.restoringBlockSnapshots;
        List<BlockSnapshot> outerSnapshots = List.copyOf(level.capturedBlockSnapshots);
        AirtightFractionationTowerPlacement previous = CURRENT.get();
        AirtightFractionationTowerPlacement placement = new AirtightFractionationTowerPlacement(context);
        level.capturedBlockSnapshots.clear();
        CURRENT.set(placement);
        try {
            return placement.finish(place);
        }
        finally {
            level.capturedBlockSnapshots.clear();
            level.capturedBlockSnapshots.addAll(outerSnapshots);
            level.captureBlockSnapshots = capturing;
            level.restoringBlockSnapshots = restoring;
            if (previous == null) {
                CURRENT.remove();
            }
            else {
                CURRENT.set(previous);
            }
        }
    }

    public static boolean ownsRestore(UseOnContext context, BlockSnapshot snapshot) {
        AirtightFractionationTowerPlacement placement = CURRENT.get();
        return placement != null && placement.context == context && placement.assembly != null && placement.assembly.contains(snapshot);
    }

    public static void useEventCount(UseOnContext context, boolean usingEventCount) {
        AirtightFractionationTowerPlacement placement = CURRENT.get();
        if (placement != null && placement.context == context) {
            placement.usingEventCount = usingEventCount;
        }
    }

    static void assembled(UseOnContext context, Player player, AirtightFractionationTowerAssembly assembly) {
        AirtightFractionationTowerPlacement placement = CURRENT.get();
        if (placement == null || placement.context != context) {
            assembly.awardTo(player);
            return;
        }

        placement.assembly = assembly;
    }

    static void consumePanel(UseOnContext context) {
        context.getItemInHand().shrink(1);
        AirtightFractionationTowerPlacement placement = CURRENT.get();
        if (placement != null && placement.context == context) {
            placement.charged = true;
        }
    }

    private InteractionResult finish(Supplier<InteractionResult> place) {
        InteractionResult result;
        try {
            result = place.get();
        }
        catch (RuntimeException | Error failure) {
            if (charged && !usingEventCount) {
                context.getItemInHand().grow(1);
            }
            if (assembly != null) {
                context.getLevel().captureBlockSnapshots = false;
                try {
                    assembly.cancelPlacement();
                }
                catch (RuntimeException | Error recoveryFailure) {
                    failure.addSuppressed(recoveryFailure);
                }
            }
            throw failure;
        }

        if (assembly == null) {
            return result;
        }

        if (!result.consumesAction()) {
            assembly.cancelPlacement();
            return result;
        }

        Player player = context.getPlayer();
        if (player != null) {
            assembly.awardTo(player);
        }
        return result;
    }
}
