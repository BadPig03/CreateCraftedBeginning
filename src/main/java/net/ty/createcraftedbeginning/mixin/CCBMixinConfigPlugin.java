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
    private static final String BLOCK_GETTER_MIXIN = "net.ty.createcraftedbeginning.mixin.common.minecraft.BlockGetterMixin";
    private static final String MIRROR_BUFFER_MIXIN = "net.ty.createcraftedbeginning.mixin.client.minecraft.BufferBuilderMixin";
    private static final boolean CUSTOM_VERTEX_WRITER_AVAILABLE = hasClassResource("net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter") || hasClassResource("org.embeddedt.embeddium.api.vertex.buffer.VertexBufferWriter");
    private static final String BASIN_TRANSACTION_ACCESS_MIXIN = "net.ty.createcraftedbeginning.mixin.common.create.BasinBlockEntityTransactionAccessMixin";
    private static final boolean BASIN_TRANSACTION_ACCESS_AVAILABLE = hasFieldResource("com.simibubi.create.content.processing.basin.BasinBlockEntity", "spoutputBuffer", "Ljava/util/List;") && hasFieldResource("com.simibubi.create.content.processing.basin.BasinBlockEntity", "spoutputFluidBuffer", "Ljava/util/List;");
    private static final boolean JEI_RECIPE_TRANSFER_AVAILABLE = hasClassResource("mezz.jei.api.recipe.transfer.IRecipeTransferError");
    private static final boolean KUBEJS_HAND_AVAILABLE = hasClassResource("dev.latvian.mods.kubejs.command.InformationCommands");
    private static final boolean FUNCTIONAL_STORAGE_AVAILABLE = hasClassResource("com.buuz135.functionalstorage.FunctionalStorage");
    private static final boolean SABLE_ASSEMBLY_AVAILABLE = hasClassResource("dev.ryanhcode.sable.api.SubLevelAssemblyHelper");

    private static boolean hasClassResource(String className) {
        ClassLoader classLoader = CCBMixinConfigPlugin.class.getClassLoader();
        return classLoader != null && classLoader.getResource(className.replace('.', '/') + ".class") != null;
    }

    @SuppressWarnings("SameParameterValue")
    private static boolean hasFieldResource(String className, String fieldName, String descriptor) {
        ClassLoader classLoader = CCBMixinConfigPlugin.class.getClassLoader();
        if (classLoader == null) {
            return false;
        }

        ClassNode classNode;
        try {
            URL resource = classLoader.getResource(className.replace('.', '/') + ".class");
            if (resource == null) {
                return false;
            }

            try (InputStream inputStream = resource.openStream()) {
                classNode = new ClassNode();
                new ClassReader(inputStream).accept(classNode, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            }
        }
        catch (IOException | RuntimeException exception) {
            LogUtils.getLogger().warn("Failed to inspect field '{}' in '{}'; disabling basin transaction access.", fieldName, className, exception);
            return false;
        }

        return classNode.fields.stream().anyMatch(field -> field.name.equals(fieldName) && field.desc.equals(descriptor));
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
        if (mixinClassName.endsWith(".FactoryPanelNativeDropsMixin")) {
            return !hasClassResource("com.yision.fluidlogistics.content.logistics.factoryGauge.FactoryGaugeDropPolicy");
        }
        if (mixinClassName.startsWith("net.ty.createcraftedbeginning.mixin.compat.fluidlogistics.") || mixinClassName.startsWith("net.ty.createcraftedbeginning.mixin.compat.simulated.")) {
            return hasClassResource(targetClassName);
        }
        switch (mixinClassName) {
            case BLOCK_GETTER_MIXIN-> {
                return !SABLE_ASSEMBLY_AVAILABLE;
            }
            case MIRROR_BUFFER_MIXIN -> {
                return !CUSTOM_VERTEX_WRITER_AVAILABLE;
            }
            case BASIN_TRANSACTION_ACCESS_MIXIN -> {
                return BASIN_TRANSACTION_ACCESS_AVAILABLE;
            }
        }

        if (mixinClassName.startsWith("net.ty.createcraftedbeginning.mixin.compat.kubejs.")) {
            return KUBEJS_HAND_AVAILABLE;
        }
        else if (mixinClassName.startsWith("net.ty.createcraftedbeginning.mixin.compat.jei.")) {
            return JEI_RECIPE_TRANSFER_AVAILABLE;
        }
        else if (mixinClassName.startsWith("net.ty.createcraftedbeginning.mixin.compat.functionalstorage.")) {
            return FUNCTIONAL_STORAGE_AVAILABLE;
        }
        else if (mixinClassName.startsWith("net.ty.createcraftedbeginning.mixin.compat.sable.")) {
            return SABLE_ASSEMBLY_AVAILABLE;
        }
        return true;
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
