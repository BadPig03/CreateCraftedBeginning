package net.ty.createcraftedbeginning.content.airtights.gascanister.container;

import net.createmod.catnip.nbt.NBTHelper;
import net.createmod.catnip.theme.Color;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.api.canister.CanisterCapabilities;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.gascanister.CanisterDisplayColors;
import net.ty.createcraftedbeginning.content.airtights.gascanister.GasCanisterContainerContents;
import net.ty.createcraftedbeginning.content.airtights.gascanister.GasCanisterOverlayPacket;
import net.ty.createcraftedbeginning.content.airtights.gascanister.GasCanisterOverlayPacket.Source;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerSuppliers.CanisterSupplierSnapshot;
import net.ty.createcraftedbeginning.platform.client.ClientContextBridge;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CanisterContainerClients {
    public static final String COMPOUND_KEY_STORED_GAS_TYPE = "CreateCraftedBeginningStoredGasType";

    private static final int BAR_WIDTH = 13;
    private static volatile OverlayReadings syncedReadings = OverlayReadings.UNSYNCED;

    private CanisterContainerClients() {
    }

    @OnlyIn(Dist.CLIENT)
    public static void updateDisplayedGasState(GasStack content, long maxAmount, long pressurePa, int packType, boolean creative) {
        syncedReadings = new OverlayReadings(DisplayedGasState.synced(content, maxAmount, pressurePa, packType, creative), DisplayedGasState.EMPTY);
    }

    @OnlyIn(Dist.CLIENT)
    public static void updateDisplayedGasState(GasCanisterOverlayPacket packet) {
        syncedReadings = new OverlayReadings(DisplayedGasState.fromSource(packet.primary()), packet.additionalEquipment().map(DisplayedGasState::fromSource).orElse(DisplayedGasState.EMPTY));
    }

    @OnlyIn(Dist.CLIENT)
    public static void clearDisplayedGasState() {
        syncedReadings = OverlayReadings.UNSYNCED;
    }

    @OnlyIn(Dist.CLIENT)
    public static OverlayReadings getSyncedOverlayReadings() {
        return syncedReadings;
    }

    @OnlyIn(Dist.CLIENT)
    public static boolean isBarVisible() {
        return getDisplayedGasState(false).isBarVisible();
    }

    @OnlyIn(Dist.CLIENT)
    public static int getBarColor() {
        return getDisplayedGasState(false).getBarColor();
    }

    public static int getBarColor(ItemStack canister) {
        if (!(canister.getCapability(CanisterCapabilities.ITEM) instanceof GasCanisterContainerContents canisterContents)) {
            return 0;
        }

        long amount = canisterContents.getGasInTank(0).getAmount();
        long maxAmount = canisterContents.getTankMaxAmount(0);
        if (amount == 0 || maxAmount == 0) {
            return 0;
        }

        float gasRatio = Mth.clamp((float) amount / maxAmount, 0.0f, 1.0f);
        return Color.mixColors(CanisterDisplayColors.COLOR_CYAN, CanisterDisplayColors.COLOR_WHITE, gasRatio);
    }

    @OnlyIn(Dist.CLIENT)
    public static int getBarWidth() {
        return getDisplayedGasState(false).getBarWidth();
    }

    public static int getBarWidth(ItemStack canister) {
        if (!(canister.getCapability(CanisterCapabilities.ITEM) instanceof GasCanisterContainerContents canisterContents)) {
            return 0;
        }

        long amount = canisterContents.getGasInTank(0).getAmount();
        long maxAmount = canisterContents.getTankMaxAmount(0);
        if (amount == 0 || maxAmount == 0) {
            return 0;
        }

        float gasRatio = Mth.clamp((float) amount / maxAmount, 0.0f, 1.0f);
        return Math.round(BAR_WIDTH * gasRatio);
    }

    @OnlyIn(Dist.CLIENT)
    public static GasStack getDisplayedGasContent() {
        return getDisplayedGasState(false).content();
    }

    @OnlyIn(Dist.CLIENT)
    public static long getDisplayedGasPressurePa() {
        return getDisplayedGasState(false).pressurePa();
    }

    public static Gas getStoredGasType(Player player) {
        ResourceLocation gasId = NBTHelper.readResourceLocation(player.getPersistentData(), COMPOUND_KEY_STORED_GAS_TYPE);
        return Gas.findById(gasId);
    }

    @OnlyIn(Dist.CLIENT)
    public static DisplayedGasState getDisplayedEquipmentGasState() {
        return getDisplayedGasState(true);
    }

    @OnlyIn(Dist.CLIENT)
    private static DisplayedGasState getDisplayedGasState(boolean equipment) {
        Player player = ClientContextBridge.getClientPlayer();
        if (player == null) {
            return DisplayedGasState.EMPTY;
        }

        OverlayReadings readings = syncedReadings;
        DisplayedGasState primary = readings.primary();
        if (primary.synced()) {
            if (equipment) {
                return readings.equipment();
            }

            return primary;
        }

        CanisterSupplierSnapshot fallbackGasInfo = CanisterContainerSuppliers.getFirstCanisterSupplierSnapshot(player, equipment ? CanisterContainerSuppliers::isOrdinaryEquipmentFuel : gas -> true);
        GasStack gasContent = fallbackGasInfo.content();
        if (gasContent.isEmpty()) {
            return DisplayedGasState.EMPTY;
        }

        return DisplayedGasState.fallback(gasContent, fallbackGasInfo.maxAmount(), fallbackGasInfo.pressurePa(), fallbackGasInfo.creative());
    }

    public record OverlayReadings(DisplayedGasState primary, DisplayedGasState additionalEquipment) {
        private static final OverlayReadings UNSYNCED = new OverlayReadings(DisplayedGasState.UNSYNCED, DisplayedGasState.EMPTY);

        public DisplayedGasState equipment() {
            if (!CanisterContainerSuppliers.isOrdinaryEquipmentFuel(primary.content.getGasType())) {
                return additionalEquipment;
            }

            return primary;
        }
    }

    public record DisplayedGasState(GasStack content, long maxAmount, long pressurePa, int packType, boolean creative, boolean synced) {
        private static final DisplayedGasState EMPTY = new DisplayedGasState(GasStack.EMPTY, -1, 0, Source.SINGLE_CANISTER, false, false);
        private static final DisplayedGasState UNSYNCED = new DisplayedGasState(GasStack.EMPTY, -1, 0, Source.SINGLE_CANISTER, false, false);

        public DisplayedGasState {
            content = content.copy();
            pressurePa = Math.max(0, pressurePa);
        }

        private static DisplayedGasState fromSource(Source source) {
            return synced(source.content(), source.maxAmount(), source.pressurePa(), source.packType(), source.creative());
        }

        private static DisplayedGasState synced(GasStack content, long maxAmount, long pressurePa, int packType, boolean creative) {
            return new DisplayedGasState(content, maxAmount, pressurePa, packType, creative, true);
        }

        private static DisplayedGasState fallback(GasStack content, long maxAmount, long pressurePa, boolean creative) {
            return new DisplayedGasState(content, maxAmount, pressurePa, Source.SINGLE_CANISTER, creative, false);
        }

        @Override
        public GasStack content() {
            return content.copy();
        }

        public boolean isBarVisible() {
            return !content.isEmpty() && (creative || maxAmount > 0);
        }

        public int getBarWidth() {
            return Math.round(BAR_WIDTH * getGasRatio());
        }

        public int getBarColor() {
            float gasRatio = getGasRatio();
            if (gasRatio == 0) {
                return 0;
            }

            return Color.mixColors(CanisterDisplayColors.COLOR_CYAN, CanisterDisplayColors.COLOR_WHITE, gasRatio);
        }

        private float getGasRatio() {
            if (content.isEmpty()) {
                return 0;
            }

            if (creative) {
                return 1;
            }

            if (maxAmount <= 0) {
                return 0;
            }

            return Mth.clamp((float) content.getAmount() / maxAmount, 0.0f, 1.0f);
        }
    }
}
