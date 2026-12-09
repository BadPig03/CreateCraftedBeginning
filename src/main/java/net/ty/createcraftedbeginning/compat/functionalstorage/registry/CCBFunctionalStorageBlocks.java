package net.ty.createcraftedbeginning.compat.functionalstorage.registry;

import com.buuz135.functionalstorage.FunctionalStorage.DrawerType;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.tterrag.registrate.util.entry.BlockEntry;
import com.tterrag.registrate.util.nullness.NonNullBiConsumer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.block.Blocks;
import net.ty.createcraftedbeginning.compat.functionalstorage.GasDrawerBlock;
import net.ty.createcraftedbeginning.registry.CCBCreativeTabLayout.CCBCreativeTabSection;
import net.ty.createcraftedbeginning.registry.CCBCreativeTabs;
import net.ty.createcraftedbeginning.registry.registrate.CCBRegistrateProvider;

import javax.annotation.ParametersAreNonnullByDefault;

import static net.ty.createcraftedbeginning.registry.registrate.CCBCreativeSectionTracker.inSection;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CCBFunctionalStorageBlocks {
    private static final CreateRegistrate CCB_REGISTRATE = CCBRegistrateProvider.get();

    public static final BlockEntry<GasDrawerBlock> GAS_DRAWER_1_BLOCK = CCB_REGISTRATE.block("gas_drawer_1", properties -> new GasDrawerBlock(DrawerType.X_1, properties)).initialProperties(() -> Blocks.STONE_BRICKS).blockstate(NonNullBiConsumer.noop()).lang("Gas Drawer (1x1)").item().model(NonNullBiConsumer.noop()).build().transform(inSection(CCBCreativeTabSection.AIRTIGHTS)).register();
    public static final BlockEntry<GasDrawerBlock> GAS_DRAWER_2_BLOCK = CCB_REGISTRATE.block("gas_drawer_2", properties -> new GasDrawerBlock(DrawerType.X_2, properties)).initialProperties(() -> Blocks.STONE_BRICKS).blockstate(NonNullBiConsumer.noop()).lang("Gas Drawer (1x2)").item().model(NonNullBiConsumer.noop()).build().transform(inSection(CCBCreativeTabSection.AIRTIGHTS)).register();
    public static final BlockEntry<GasDrawerBlock> GAS_DRAWER_4_BLOCK = CCB_REGISTRATE.block("gas_drawer_4", properties -> new GasDrawerBlock(DrawerType.X_4, properties)).initialProperties(() -> Blocks.STONE_BRICKS).blockstate(NonNullBiConsumer.noop()).lang("Gas Drawer (2x2)").item().model(NonNullBiConsumer.noop()).build().transform(inSection(CCBCreativeTabSection.AIRTIGHTS)).register();

    public static void register() {
        CCBCreativeTabs.registerSectionTail(CCBCreativeTabSection.AIRTIGHTS, GAS_DRAWER_1_BLOCK, GAS_DRAWER_2_BLOCK, GAS_DRAWER_4_BLOCK);
    }
}
