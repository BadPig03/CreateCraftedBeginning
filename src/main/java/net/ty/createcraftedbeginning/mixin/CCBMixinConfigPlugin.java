package net.ty.createcraftedbeginning.mixin;

import com.mojang.logging.LogUtils;
import net.minecraft.MethodsReturnNonnullByDefault;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import javax.annotation.ParametersAreNonnullByDefault;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.List;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CCBMixinConfigPlugin implements IMixinConfigPlugin {
    private static final String MIXIN_PREFIX = "net.ty.createcraftedbeginning.mixin.";
    private static final String COMPAT_PREFIX = MIXIN_PREFIX + "compat.";

    private static final boolean CUSTOM_VERTEX_WRITER_AVAILABLE = hasClassResource("net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter") || hasClassResource("org.embeddedt.embeddium.api.vertex.buffer.VertexBufferWriter");
    private static final boolean BASIN_TRANSACTION_ACCESS_AVAILABLE = hasBasinTransactionBuffers();
    private static final boolean JEI_RECIPE_TRANSFER_AVAILABLE = hasClassResource("mezz.jei.api.recipe.transfer.IRecipeTransferError");
    private static final boolean KUBEJS_HAND_AVAILABLE = hasClassResource("dev.latvian.mods.kubejs.command.InformationCommands");
    private static final boolean FUNCTIONAL_STORAGE_AVAILABLE = hasClassResource("com.buuz135.functionalstorage.FunctionalStorage");
    private static final boolean SABLE_ASSEMBLY_AVAILABLE = hasClassResource("dev.ryanhcode.sable.api.SubLevelAssemblyHelper");

    private static final boolean DEPLOYER_PANEL_DROPS = hasDeployerPanelDrops();
    private static final boolean NATIVE_PANEL_DROPS = !DEPLOYER_PANEL_DROPS && !hasClassResource("com.yision.fluidlogistics.content.logistics.factoryGauge.FactoryGaugeDropPolicy");

    private static boolean hasBasinTransactionBuffers() {
        ClassNode basin = findClassNode("com.simibubi.create.content.processing.basin.BasinBlockEntity");
        return basin != null && hasListField(basin, "spoutputBuffer") && hasListField(basin, "spoutputFluidBuffer");
    }

    private static boolean hasListField(ClassNode owner, String name) {
        return owner.fields.stream().anyMatch(field -> name.equals(field.name) && "Ljava/util/List;".equals(field.desc));
    }

    private static boolean hasDeployerPanelDrops() {
        ClassNode mixin = findClassNode("net.liukrast.deployer.lib.mixin.FactoryPanelBlockMixin");
        String descriptor = "(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/storage/loot/LootParams$Builder;)Ljava/util/List;";
        return mixin != null && mixin.methods.stream().anyMatch(method -> "getDrops".equals(method.name) && descriptor.equals(method.desc));
    }

    private static boolean hasClassResource(String className) {
        return findClassResource(className) != null;
    }

    private static @Nullable URL findClassResource(String className) {
        ClassLoader loader = CCBMixinConfigPlugin.class.getClassLoader();
        if (loader == null) {
            return null;
        }

        return loader.getResource(className.replace('.', '/') + ".class");
    }

    private static @Nullable ClassNode findClassNode(String className) {
        try {
            URL resource = findClassResource(className);
            if (resource == null) {
                return null;
            }

            try (InputStream inputStream = resource.openStream()) {
                ClassNode classNode = new ClassNode();
                new ClassReader(inputStream).accept(classNode, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                return classNode;
            }
        }
        catch (IOException | RuntimeException exception) {
            LogUtils.getLogger().warn("Failed to inspect class '{}' for Mixin compatibility.", className, exception);
            return null;
        }
    }

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public @Nullable String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!mixinClassName.startsWith(COMPAT_PREFIX)) {
            return switch (mixinClassName) {
                case MIXIN_PREFIX + "common.minecraft.BlockGetterMixin" -> !SABLE_ASSEMBLY_AVAILABLE;
                case MIXIN_PREFIX + "client.minecraft.BufferBuilderMixin" -> !CUSTOM_VERTEX_WRITER_AVAILABLE;
                case MIXIN_PREFIX + "common.create.BasinBlockEntityTransactionAccessMixin" -> BASIN_TRANSACTION_ACCESS_AVAILABLE;
                case MIXIN_PREFIX + "common.create.FactoryPanelNativeDropsMixin", MIXIN_PREFIX + "common.create.FactoryPanelBlockEntityNativeDropsMixin" -> NATIVE_PANEL_DROPS;
                default -> true;
            };
        }

        int start = COMPAT_PREFIX.length();
        int end = mixinClassName.indexOf('.', start);
        return end < 0 || switch (mixinClassName.substring(start, end)) {
            case "deployer" -> DEPLOYER_PANEL_DROPS;
            case "fluidlogistics", "simulated" -> hasClassResource(targetClassName);
            case "functionalstorage" -> FUNCTIONAL_STORAGE_AVAILABLE;
            case "jei" -> JEI_RECIPE_TRANSFER_AVAILABLE;
            case "kubejs" -> KUBEJS_HAND_AVAILABLE;
            case "sable" -> SABLE_ASSEMBLY_AVAILABLE;
            default -> true;
        };
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public @Nullable List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
