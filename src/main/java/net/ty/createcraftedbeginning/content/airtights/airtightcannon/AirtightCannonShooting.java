package net.ty.createcraftedbeginning.content.airtights.airtightcannon;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.equipment.zapper.ShootableGadgetItemMethods;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.api.cannonhandlers.AirtightCannonHandler;
import net.ty.createcraftedbeginning.api.cannonhandlers.AirtightCannonHandlers;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.GasUsageContext;
import net.ty.createcraftedbeginning.api.weatherflares.WeatherFlare;
import net.ty.createcraftedbeginning.api.weatherflares.WeatherFlareEffect;
import net.ty.createcraftedbeginning.api.weatherflares.WeatherFlareHandler;
import net.ty.createcraftedbeginning.api.weatherflares.WeatherFlareHandlers;
import net.ty.createcraftedbeginning.api.weatherflares.WeatherFlareSources.Source;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.airtights.airtightcannon.windcharge.AirtightCannonWindChargeProjectileEntity;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerClients;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerConsumers;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerConsumers.AffordableFuel;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerSuppliers;
import net.ty.createcraftedbeginning.content.airtights.potiongas.PotionGas;
import net.ty.createcraftedbeginning.content.airtights.weatherflares.projectile.WeatherFlareProjectileEntity;
import net.ty.createcraftedbeginning.foundation.transaction.ResourceTransaction;
import net.ty.createcraftedbeginning.foundation.transaction.TransactionParticipant;
import net.ty.createcraftedbeginning.gas.interaction.GasInteractionFeedback;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightCannonShooting {
    private static final int BASE_COOLDOWN = 20;
    private static final int COOLDOWN_REDUCTION_PER_LEVEL = 3;
    private static final int DUAL_WIELD_COOLDOWN_NUMERATOR = 2;
    private static final int DUAL_WIELD_COOLDOWN_DENOMINATOR = 3;
    private static final double MUZZLE_DISTANCE = 0.75;
    private static final int EXTRA_CHARGES_PER_MULTISHOT_LEVEL = 2;
    private static final float BASE_KNOCKBACK = 0.1f;
    private static final float KNOCKBACK_PER_PUNCH_LEVEL = 0.25f;
    private static final double LAUNCH_SPEED = 2;
    private static final double MULTISHOT_SPREAD_RADIUS = 0.1;
    private static final float SPREAD_JITTER_DEGREES = 45;
    private static final float POWER_MULTIPLIER_PER_LEVEL = 0.2f;

    private AirtightCannonShooting() {
    }

    static boolean fireFlares(Level level, Player player, InteractionHand hand, Source source) {
        ItemStack flareStack = source.createShotStack();
        if (!(level instanceof ServerLevel serverLevel) || !(flareStack.getItem() instanceof WeatherFlare flare)) {
            return false;
        }

        Vec3 lookDirection = player.getLookAngle().normalize();
        Vec3 barrelPos = player.getEyePosition().add(lookDirection.scale(MUZZLE_DISTANCE));
        WeatherFlareEffect effect = flare.getWeatherEffect();
        if (effect != null) {
            WeatherFlareHandler handler = WeatherFlareHandlers.resolve(serverLevel.dimension());
            if (handler == null) {
                GasInteractionFeedback.sendWarningFeedback(player, "gui.airtight_cannon.weather_dimension_unsupported");
                return false;
            }

            if (!handler.supports(serverLevel, barrelPos, effect)) {
                GasInteractionFeedback.sendWarningFeedback(player, "gui.airtight_cannon.weather_effect_unsupported");
                return false;
            }
        }

        ItemStack cannon = player.getItemInHand(hand);
        Optional<AffordableFuel> fuel = findShotFuel(player, 1, false);
        if (fuel.isEmpty()) {
            return false;
        }

        int infinityLevel = getEnchantmentLevel(cannon, Enchantments.INFINITY);
        boolean copied = player.hasInfiniteMaterials() || infinityLevel > 0;

        if (!commitShot(player, fuel.get(), projectiles -> {
            WeatherFlareProjectileEntity flareProjectile = new WeatherFlareProjectileEntity(level, flareStack, barrelPos.y);
            projectiles.add(flareProjectile);
            if (!copied && !source.contains(flareStack)) {
                return false;
            }

            flareProjectile.setPos(barrelPos);
            flareProjectile.setOwner(player);
            flareProjectile.setDeltaMovement(lookDirection);
            flareProjectile.setCopied(copied);
            return flareProjectile.tryLaunch(() -> copied || source.consumeOne(flareStack));
        })) {
            return false;
        }

        finishShot(player, cannon, hand, barrelPos);
        return true;
    }

    static boolean spawnWindCharges(Level level, Player player, InteractionHand hand) {
        ItemStack cannon = player.getItemInHand(hand);
        int windChargeCount = EXTRA_CHARGES_PER_MULTISHOT_LEVEL * getEnchantmentLevel(cannon, Enchantments.MULTISHOT) + 1;
        Optional<AffordableFuel> fuel = findShotFuel(player, windChargeCount, true);
        if (fuel.isEmpty()) {
            return false;
        }

        AffordableFuel selectedFuel = fuel.get();
        int punchLevel = getEnchantmentLevel(cannon, Enchantments.PUNCH);
        int powerLevel = getEnchantmentLevel(cannon, Enchantments.POWER);
        boolean hasFlame = getEnchantmentLevel(cannon, Enchantments.FLAME) > 0;
        float effectMultiplier = 1 + powerLevel * POWER_MULTIPLIER_PER_LEVEL;
        float knockbackMultiplier = BASE_KNOCKBACK + punchLevel * KNOCKBACK_PER_PUNCH_LEVEL;

        Vec3 lookDirection = player.getLookAngle().normalize();
        Vec3 barrelPos = player.getEyePosition().add(lookDirection.scale(MUZZLE_DISTANCE));
        Vec3 baseMotion = lookDirection.scale(LAUNCH_SPEED);
        if (!commitShot(player, selectedFuel, projectiles -> {
            RandomSource random = level.getRandom();
            Vec3 spreadBase = windChargeCount > 1 ? VecHelper.rotate(new Vec3(0, MULTISHOT_SPREAD_RADIUS, 0), 360 * random.nextFloat(), Axis.Z) : Vec3.ZERO;
            float spreadStepDegrees = 360.0f / windChargeCount;
            GasStack ammunition = selectedFuel.gasContent();
            for (int projectileIndex = 0; projectileIndex < windChargeCount; projectileIndex++) {
                Vec3 projectileMotion = baseMotion;
                if (windChargeCount > 1) {
                    float spreadJitterDegrees = SPREAD_JITTER_DEGREES * (random.nextFloat() - 0.5f);
                    Vec3 spreadOffset = VecHelper.rotate(spreadBase, projectileIndex * spreadStepDegrees + spreadJitterDegrees, Axis.Z);
                    projectileMotion = projectileMotion.add(VecHelper.lookAt(spreadOffset, baseMotion));
                }

                AirtightCannonWindChargeProjectileEntity windCharge = new AirtightCannonWindChargeProjectileEntity(level, ammunition, projectileMotion);
                projectiles.add(windCharge);
                windCharge.setPos(barrelPos);
                windCharge.setOwner(player);
                windCharge.setDeltaMovement(projectileMotion);
                windCharge.setSourcePressurePa(selectedFuel.sourcePressurePa());
                windCharge.setMultiplier(effectMultiplier);
                windCharge.setKnockback(knockbackMultiplier);
                windCharge.setFlame(hasFlame);
                if (!level.addFreshEntity(windCharge)) {
                    return false;
                }
            }
            return true;
        })) {
            return false;
        }

        finishShot(player, cannon, hand, barrelPos);
        return true;
    }

    private static Optional<AffordableFuel> resolveShotFuel(Player player, int projectileCount, boolean windCharge) {
        double rawGasConsumption = (double) CCBConfig.server().equipment.airtightCannon.gasPerShot.get() * projectileCount;
        ToDoubleFunction<GasUsageContext> cost = context -> {
            AirtightCannonHandler handler = AirtightCannonHandlers.resolveForEquipment(context.gasType());
            return rawGasConsumption * handler.getGasConsumptionMultiplier();
        };
        if (windCharge) {
            return CanisterContainerConsumers.quoteFirstSource(player, cost, gas -> {
                if (!(gas instanceof PotionGas)) {
                    return null;
                }

                return DataComponents.POTION_CONTENTS;
            });
        }

        Gas selectedGas = CanisterContainerClients.getStoredGasType(player);
        return CanisterContainerConsumers.findAffordableFuel(player, selectedGas, cost);
    }

    private static Optional<AffordableFuel> findShotFuel(Player player, int projectileCount, boolean windCharge) {
        Optional<AffordableFuel> fuel = resolveShotFuel(player, projectileCount, windCharge);
        if (fuel.isEmpty()) {
            GasInteractionFeedback.sendInsufficientGasWarning(player, CanisterContainerSuppliers.getFirstAvailableGasContent(player));
        }

        return fuel;
    }

    private static boolean commitShot(Player player, AffordableFuel fuel, Predicate<List<Entity>> spawn) {
        List<Entity> projectiles = new ArrayList<>();
        TransactionParticipant<Boolean> operation = ResourceTransaction.participant(() -> true, () -> Boolean.TRUE, () -> spawn.test(projectiles), ignored -> projectiles.forEach(Entity::discard));
        if (CanisterContainerConsumers.executeWithFuel(player, fuel, operation)) {
            return true;
        }

        if (projectiles.isEmpty()) {
            GasInteractionFeedback.sendInsufficientGasWarning(player, fuel.gasContent());
        }
        return false;
    }

    private static void finishShot(Player player, ItemStack cannon, InteractionHand hand, Vec3 barrelPos) {
        int cooldown = BASE_COOLDOWN - COOLDOWN_REDUCTION_PER_LEVEL * getEnchantmentLevel(cannon, Enchantments.QUICK_CHARGE);
        ItemStack other = hand == InteractionHand.MAIN_HAND ? player.getOffhandItem() : player.getMainHandItem();
        if (other.is(cannon.getItem())) {
            cooldown = cooldown * DUAL_WIELD_COOLDOWN_NUMERATOR / DUAL_WIELD_COOLDOWN_DENOMINATOR;
            if (hand == InteractionHand.MAIN_HAND) {
                cannon.set(AllDataComponents.SHAPER_SWAP, true);
            }
            else {
                other.remove(AllDataComponents.SHAPER_SWAP);
            }
        }
        player.getCooldowns().addCooldown(cannon.getItem(), Math.max(1, cooldown));
        ShootableGadgetItemMethods.sendPackets(player, isSelf -> new AirtightCannonPacket(barrelPos, hand, isSelf));
    }

    private static int getEnchantmentLevel(ItemStack cannon, ResourceKey<Enchantment> enchantment) {
        return cannon.getTagEnchantments().entrySet().stream().filter(entry -> entry.getKey().is(enchantment)).findFirst().map(Entry::getValue).orElse(0);
    }
}
