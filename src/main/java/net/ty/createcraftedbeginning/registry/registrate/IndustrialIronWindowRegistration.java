package net.ty.createcraftedbeginning.registry.registrate;

import com.simibubi.create.Create;
import com.simibubi.create.content.decoration.palettes.ConnectedGlassPaneBlock;
import com.simibubi.create.content.decoration.palettes.WindowBlock;
import com.simibubi.create.foundation.block.connected.GlassPaneCTBehaviour;
import com.simibubi.create.foundation.block.connected.HorizontalCTBehaviour;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.tterrag.registrate.builders.BlockBuilder;
import com.tterrag.registrate.providers.loot.RegistrateBlockLootTables;
import com.tterrag.registrate.util.nullness.NonNullUnaryOperator;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.Tags.Items;
import net.ty.createcraftedbeginning.client.render.CCBSpriteShifts;
import org.jetbrains.annotations.Contract;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Function;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class IndustrialIronWindowRegistration {
    private static final String TEXTURE = "block/industrial_iron/exposed_industrial_iron_window";

    private IndustrialIronWindowRegistration() {
    }

    @Contract(pure = true)
    public static NonNullUnaryOperator<BlockBuilder<WindowBlock, CreateRegistrate>> window() {
        return builder -> builder.initialProperties(() -> Blocks.GLASS).properties(properties -> properties.mapColor(MapColor.COLOR_GRAY).isValidSpawn((state, level, pos, type) -> false).isRedstoneConductor((state, level, pos) -> false).isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)).tag(BlockTags.IMPERMEABLE).onRegister(CreateRegistrate.connectedTextures(() -> new HorizontalCTBehaviour(CCBSpriteShifts.EXPOSED_INDUSTRIAL_IRON_WINDOW))).blockstate((context, provider) -> provider.simpleBlock(context.get(), provider.models().cubeColumn(context.getName(), provider.modLoc(TEXTURE), provider.modLoc(TEXTURE + "_end")).renderType("minecraft:cutout"))).loot(RegistrateBlockLootTables::dropWhenSilkTouch).simpleItem();
    }

    @Contract(pure = true)
    public static NonNullUnaryOperator<BlockBuilder<ConnectedGlassPaneBlock, CreateRegistrate>> windowPane() {
        return builder -> builder.initialProperties(() -> Blocks.GLASS_PANE).properties(properties -> properties.mapColor(MapColor.COLOR_GRAY)).tag(Tags.Blocks.GLASS_PANES).onRegister(CreateRegistrate.connectedTextures(() -> new GlassPaneCTBehaviour(CCBSpriteShifts.EXPOSED_INDUSTRIAL_IRON_WINDOW))).blockstate((context, provider) -> {
            String prefix = context.getName() + '_';
            Function<String, ModelFile> part = name -> provider.models().withExistingParent(prefix + name, Create.asResource("block/connected_glass_pane/" + name)).texture("pane", provider.modLoc(TEXTURE)).texture("edge", provider.modLoc(TEXTURE + "_pane_top")).renderType("minecraft:cutout_mipped");
            provider.paneBlock(context.get(), part.apply("post"), part.apply("side"), part.apply("side_alt"), part.apply("noside"), part.apply("noside_alt"));
        }).loot(RegistrateBlockLootTables::dropWhenSilkTouch).item().tag(Items.GLASS_PANES).model((context, provider) -> provider.generated(context, provider.modLoc(TEXTURE))).build();
    }
}
