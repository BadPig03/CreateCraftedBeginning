package net.ty.createcraftedbeginning.compat.fluidlogistics;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.compat.CCBCompatMods;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class FluidLogisticsStockKeeperCompat {
    private static final String PACKAGE_RESOURCE_TYPES = "com.yision.fluidlogistics.api.packager.PackageResourceTypes";
    private static final @Nullable Class<?> RESOURCE_TYPES_CLASS = findResourceTypesClass();
    private static final @Nullable Method CREATE_FLUID_KEY = findMethod("createFluidKey", FluidStack.class);
    private static final @Nullable Method GET_FLUID_PER_PACKAGE = findMethod("getFluidPerPackage");

    private FluidLogisticsStockKeeperCompat() {
    }

    public static boolean isAvailable() {
        return CREATE_FLUID_KEY != null;
    }

    public static ItemStack createFluidKey(FluidStack fluid) {
        if (fluid.isEmpty()) {
            return ItemStack.EMPTY;
        }

        Object result = invoke(CREATE_FLUID_KEY, "Failed to create a CreateFluidLogistic stock-keeper fluid key.", fluid);
        if (!(result instanceof ItemStack fluidKey) || fluidKey.isEmpty()) {
            return ItemStack.EMPTY;
        }

        return fluidKey.copyWithCount(1);
    }

    public static int getFluidPerPackage(int fallback) {
        Object result = invoke(GET_FLUID_PER_PACKAGE, "Failed to query CreateFluidLogistic fluid package capacity.");
        if (!(result instanceof Number number)) {
            return Math.max(1, fallback);
        }

        return Math.max(1, number.intValue());
    }

    private static @Nullable Object invoke(@Nullable Method method, String failureMessage, Object... arguments) {
        if (method == null) {
            return null;
        }

        try {
            return method.invoke(null, arguments);
        }
        catch (IllegalAccessException | InvocationTargetException exception) {
            if (exception instanceof InvocationTargetException target && target.getCause() instanceof Error error) {
                throw error;
            }

            CCBAPI.LOGGER.warn(failureMessage, exception);
            return null;
        }
    }

    private static @Nullable Class<?> findResourceTypesClass() {
        if (!CCBCompatMods.CREATE_FLUID_LOGISTICS.isLoaded()) {
            return null;
        }

        try {
            return Class.forName(PACKAGE_RESOURCE_TYPES, false, FluidLogisticsStockKeeperCompat.class.getClassLoader());
        }
        catch (ClassNotFoundException | LinkageError exception) {
            CCBAPI.LOGGER.warn("CreateFluidLogistic is installed, but its package-resource API is unavailable; mixed gas/fluid stock-keeper transfer will not include fluids.", exception);
            return null;
        }
    }

    private static @Nullable Method findMethod(String methodName, Class<?>... parameterTypes) {
        if (RESOURCE_TYPES_CLASS == null) {
            return null;
        }

        try {
            return RESOURCE_TYPES_CLASS.getMethod(methodName, parameterTypes);
        }
        catch (NoSuchMethodException | SecurityException exception) {
            CCBAPI.LOGGER.warn("CreateFluidLogistic package-resource API method '{}' is unavailable.", methodName, exception);
            return null;
        }
    }
}
