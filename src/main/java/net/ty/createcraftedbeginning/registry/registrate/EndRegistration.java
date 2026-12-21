package net.ty.createcraftedbeginning.registry.registrate;

import com.simibubi.create.foundation.block.connected.SimpleCTBehaviour;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.tterrag.registrate.builders.BlockBuilder;
import com.tterrag.registrate.util.nullness.NonNullUnaryOperator;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.ExplosionCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition.Builder;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.ty.createcraftedbeginning.client.render.CCBSpriteShifts;
import net.ty.createcraftedbeginning.content.end.endwarpgate.EndWarpGateFrameBlock;
import net.ty.createcraftedbeginning.foundation.block.CCBSharedProperties;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import javax.annotation.ParametersAreNonnullByDefault;

import static net.minecraft.advancements.critereon.StatePropertiesPredicate.Builder.properties;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class EndRegistration {
    private static final float GATE_BLAST_RESISTANCE = 3600000.0f;

    private EndRegistration() {
    }

    @Contract(pure = true)
    public static <B extends Block> @NotNull NonNullUnaryOperator<BlockBuilder<B, CreateRegistrate>> endAlloyBlock() {
        return builder -> builder.blockstate((context, provider) -> provider.simpleBlock(context.get(), provider.models().cubeAll(context.getName(), provider.modLoc("block/end_alloy_block")))).item().properties(properties -> properties.rarity(Rarity.UNCOMMON)).build();
    }

    @Contract(pure = true)
    public static <B extends Block> @NotNull NonNullUnaryOperator<BlockBuilder<B, CreateRegistrate>> endAlloyBlockProperties() {
        return builder -> builder.initialProperties(CCBSharedProperties::obsidian).tag(BlockTags.MINEABLE_WITH_PICKAXE).properties(properties -> properties.mapColor(MapColor.COLOR_GREEN));
    }

    @Contract(pure = true)
    public static <B extends Block> @NotNull NonNullUnaryOperator<BlockBuilder<B, CreateRegistrate>> gateFrame() {
        return builder -> builder.properties(properties -> properties.mapColor(MapColor.SAND).requiresCorrectToolForDrops().strength(5, GATE_BLAST_RESISTANCE).sound(SoundType.NETHERITE_BLOCK).pushReaction(PushReaction.BLOCK)).tag(BlockTags.MINEABLE_WITH_PICKAXE).onRegister(CreateRegistrate.connectedTextures(() -> new SimpleCTBehaviour(CCBSpriteShifts.END_WARP_GATE_FRAME))).loot((loot, block) -> {
            Builder generated = LootItemBlockStatePropertyCondition.hasBlockStateProperties(block).setProperties(properties().hasProperty(EndWarpGateFrameBlock.GENERATED, true));
            loot.add(block, LootTable.lootTable().withPool(LootPool.lootPool().when(ExplosionCondition.survivesExplosion()).setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(Blocks.END_STONE).when(generated).otherwise(LootItem.lootTableItem(block)))));
        }).lang("End Alloy Casing").item().properties(properties -> properties.rarity(Rarity.UNCOMMON)).build();
    }

    @Contract(pure = true)
    public static <B extends Block> @NotNull NonNullUnaryOperator<BlockBuilder<B, CreateRegistrate>> gateSurface() {
        return builder -> applyGateSurface(builder).properties(properties -> properties.mapColor(MapColor.COLOR_BLACK).strength(-1, GATE_BLAST_RESISTANCE).forceSolidOn().lightLevel(state -> 15).pushReaction(PushReaction.BLOCK)).tag(BlockTags.PORTALS);
    }

    @Contract(pure = true)
    public static <B extends Block> @NotNull NonNullUnaryOperator<BlockBuilder<B, CreateRegistrate>> inactiveGateSurface() {
        return builder -> applyGateSurface(builder).properties(properties -> properties.replaceable().dynamicShape().pushReaction(PushReaction.DESTROY));
    }

    private static <B extends Block> BlockBuilder<B, CreateRegistrate> applyGateSurface(BlockBuilder<B, CreateRegistrate> builder) {
        return builder.properties(properties -> properties.noCollission().noLootTable()).blockstate((context, provider) -> provider.simpleBlock(context.get(), provider.models().getBuilder(context.getName()).texture("particle", provider.mcLoc("block/obsidian"))));
    }
}
