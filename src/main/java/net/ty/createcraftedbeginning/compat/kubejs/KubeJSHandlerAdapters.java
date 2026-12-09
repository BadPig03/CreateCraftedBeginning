package net.ty.createcraftedbeginning.compat.kubejs;

import dev.latvian.mods.rhino.Context;
import dev.latvian.mods.rhino.Function;
import dev.latvian.mods.rhino.type.TypeInfo;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.ty.createcraftedbeginning.api.armorhandlers.AirtightArmorsHandler;
import net.ty.createcraftedbeginning.api.armorhandlers.AirtightArmorsHandlerPatch;
import net.ty.createcraftedbeginning.api.armorhandlers.AirtightArmorsHandlers;
import net.ty.createcraftedbeginning.api.canister.GasConsumptionMath;
import net.ty.createcraftedbeginning.api.drillhandlers.AirtightDrillHandler;
import net.ty.createcraftedbeginning.api.drillhandlers.AirtightDrillHandlers;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.GasUnits;
import net.ty.createcraftedbeginning.api.gas.pressure.GameplayPressureProfile;
import net.ty.createcraftedbeginning.api.gas.pressure.GameplayPressureProfiles;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseContext;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseHandler;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseHandlers;
import net.ty.createcraftedbeginning.compat.kubejs.events.AirtightArmorsHandlerEvent.ArmorsHandler;
import net.ty.createcraftedbeginning.compat.kubejs.events.AirtightDrillHandlerEvent.HitDrillHandler;
import net.ty.createcraftedbeginning.compat.kubejs.events.AirtightDrillHandlerEvent.TooltipDrillHandler;
import net.ty.createcraftedbeginning.compat.kubejs.events.GasReleaseHandlerEvent.ReleaseHandler;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class KubeJSHandlerAdapters {
    private static final Set<String> ARMOR_FIELDS = Set.of("consumption", "elytraRocketDuration", "canCureEffect");
    private static final long MAX_SAFE_INTEGER = 9007199254740991L;

    private KubeJSHandlerAdapters() {
    }

    public static void registerArmors(Context context, ResourceLocation gasId, @Nullable Object settings) {
        Map<?, ?> fields = readArmorsFields(settings);
        if (fields.size() != ARMOR_FIELDS.size()) {
            throw new IllegalArgumentException("Armor handler settings must include 'consumption', 'elytraRocketDuration', and 'canCureEffect'.");
        }

        Map<EquipmentSlot, Float> consumption = readArmorsConsumption(fields.get("consumption"));
        if (consumption.size() != 4) {
            throw new IllegalArgumentException("Armor handler field 'consumption' must include 'helmet', 'chestplate', 'leggings', and 'boots'.");
        }

        int elytraRocketDuration = readElytraRocketDuration(fields.get("elytraRocketDuration"));
        Predicate<MobEffectInstance> canCureEffect = readArmorsPredicate(context, fields.get("canCureEffect"));
        AirtightArmorsHandlers.register(gasId, GameplayPressureProfiles.NORMAL, new AirtightArmorsHandler() {
            @Override
            public boolean canCureEffect(MobEffectInstance effectInstance) {
                return canCureEffect.test(effectInstance);
            }

            @Override
            public float getConsumptionMultiplier(EquipmentSlot slot) {
                return consumption.getOrDefault(slot, 1.0F);
            }

            @Override
            public int getElytraRocketDuration() {
                return elytraRocketDuration;
            }
        });
    }

    public static void modifyArmors(Context context, ResourceLocation gasId, @Nullable Object changes) {
        Map<?, ?> fields = readArmorsFields(changes);
        Map<EquipmentSlot, Float> consumption = fields.containsKey("consumption") ? readArmorsConsumption(fields.get("consumption")) : Map.of();
        Integer elytraRocketDuration = fields.containsKey("elytraRocketDuration") ? readElytraRocketDuration(fields.get("elytraRocketDuration")) : null;
        Predicate<MobEffectInstance> canCureEffect = fields.containsKey("canCureEffect") ? readArmorsPredicate(context, fields.get("canCureEffect")) : null;
        AirtightArmorsHandlers.modify(gasId, GameplayPressureProfiles.NORMAL, new AirtightArmorsHandlerPatch(consumption, elytraRocketDuration, canCureEffect));
    }

    public static void registerDrill(Context context, ResourceLocation gasId, @Nullable Object settings) {
        if (!(settings instanceof Map<?, ?> fields)) {
            throw new IllegalArgumentException("Drill handler settings must be an object.");
        }

        for (Object key : fields.keySet()) {
            switch (String.valueOf(key)) {
                case "damageBonus", "consumptionMultiplier", "onHit", "appendTooltip" -> {}
                default -> throw new IllegalArgumentException("Unknown drill handler field '" + key + "'.");
            }
        }

        int damageBonus = KubeJSToolHandlerPatches.readDrillDamageBonus(fields.get("damageBonus"));
        double consumptionMultiplier = KubeJSToolHandlerPatches.readNumber("consumptionMultiplier", fields.get("consumptionMultiplier"));
        HitDrillHandler hitHandler = null;
        if (fields.containsKey("onHit")) {
            Object callback = fields.get("onHit");
            if (!(callback instanceof Function)) {
                throw new IllegalArgumentException("Drill handler field 'onHit' must be a function; got " + callback + '.');
            }

            hitHandler = (HitDrillHandler) context.jsToJava(callback, TypeInfo.of(HitDrillHandler.class));
        }

        TooltipDrillHandler tooltipHandler = null;
        if (fields.containsKey("appendTooltip")) {
            Object callback = fields.get("appendTooltip");
            if (!(callback instanceof Function)) {
                throw new IllegalArgumentException("Drill handler field 'appendTooltip' must be a function; got " + callback + '.');
            }

            tooltipHandler = (TooltipDrillHandler) context.jsToJava(callback, TypeInfo.of(TooltipDrillHandler.class));
        }

        HitDrillHandler onHit = hitHandler;
        TooltipDrillHandler appendTooltip = tooltipHandler;
        AirtightDrillHandlers.register(gasId, GameplayPressureProfiles.NORMAL, new AirtightDrillHandler() {
            @Override
            public int getDamageAddition() {
                return damageBonus;
            }

            @Override
            public double getConsumptionMultiplier() {
                return consumptionMultiplier;
            }

            @Override
            public void appendAdditionalHoverText(ItemStack drill, TooltipContext tooltipContext, List<Component> tooltip, TooltipFlag flag) {
                if (appendTooltip == null) {
                    return;
                }

                List<Component> additions = new ArrayList<>();
                appendTooltip.apply(drill, tooltipContext, additions, flag);
                tooltip.addAll(additions);
            }

            @Override
            public void extraBehaviour(LivingEntity target, Player player, ServerLevel level) {
                AirtightDrillHandler.super.extraBehaviour(target, player, level);
                if (onHit == null) {
                    return;
                }

                onHit.apply(target, player, level);
            }
        });
    }

    public static void registerGasRelease(Context context, ResourceLocation gasId, @Nullable Object settings) {
        if (!(settings instanceof Map<?, ?> fields)) {
            throw new IllegalArgumentException("Gas release handler settings must be an object.");
        }

        for (Object key : fields.keySet()) {
            switch (String.valueOf(key)) {
                case "profileId", "amountPerEffectGU", "cooldownTicks", "showOutline", "apply" -> {}
                default -> throw new IllegalArgumentException("Unknown gas release handler field '" + key + "'.");
            }
        }

        GameplayPressureProfile profile = GameplayPressureProfiles.NORMAL;
        if (fields.containsKey("profileId")) {
            Object value = fields.get("profileId");
            if (!(value instanceof CharSequence id)) {
                throw new IllegalArgumentException("Gas release handler field 'profileId' must be a pressure profile ID string; got " + value + '.');
            }

            ResourceLocation profileId = ResourceLocation.tryParse(id.toString());
            if (profileId == null) {
                throw new IllegalArgumentException("Invalid gas release pressure profile ID '" + id + "'.");
            }

            profile = GameplayPressureProfiles.require(profileId);
        }

        long amountPerEffectGU = fields.containsKey("amountPerEffectGU") ? readGasReleaseInteger("amountPerEffectGU", fields.get("amountPerEffectGU"), MAX_SAFE_INTEGER) : GasUnits.GU_PER_KGU;
        int cooldownTicks = fields.containsKey("cooldownTicks") ? (int) readGasReleaseInteger("cooldownTicks", fields.get("cooldownTicks"), Integer.MAX_VALUE) : 1;
        boolean showOutline;
        if (fields.containsKey("showOutline")) {
            Object value = fields.get("showOutline");
            if (!(value instanceof Boolean outline)) {
                throw new IllegalArgumentException("Gas release handler field 'showOutline' must be a boolean; got " + value + '.');
            }

            showOutline = outline;
        }
        else {
            showOutline = true;
        }

        Object callback = fields.get("apply");
        if (!(callback instanceof Function)) {
            throw new IllegalArgumentException("Gas release handler field 'apply' must be a function; got " + callback + '.');
        }

        ReleaseHandler handler = (ReleaseHandler) context.jsToJava(callback, TypeInfo.of(ReleaseHandler.class));
        GasReleaseHandlers.register(gasId, profile, new GasReleaseHandler() {
            @Override
            public long getEffectInterval(GasStack gas) {
                return amountPerEffectGU;
            }

            @Override
            public int getEffectCooldown(GasStack gas) {
                return cooldownTicks;
            }

            @Override
            public boolean shouldShowOutline() {
                return showOutline;
            }

            @Override
            public void apply(GasReleaseContext releaseContext) {
                handler.apply(releaseContext);
            }
        });
    }

    private static Map<?, ?> readArmorsFields(@Nullable Object input) {
        if (!(input instanceof Map<?, ?> fields)) {
            throw new IllegalArgumentException("Armor handler parameters must be an object.");
        }

        for (Object key : fields.keySet()) {
            if (!(key instanceof String field) || !ARMOR_FIELDS.contains(field)) {
                throw new IllegalArgumentException("Unknown armor handler field '" + key + "'.");
            }
        }

        return fields;
    }

    private static Map<EquipmentSlot, Float> readArmorsConsumption(@Nullable Object value) {
        if (!(value instanceof Map<?, ?> slots)) {
            throw new IllegalArgumentException("Armor handler field 'consumption' must be an object.");
        }

        Map<EquipmentSlot, Float> consumption = new EnumMap<>(EquipmentSlot.class);
        for (Entry<?, ?> slot : slots.entrySet()) {
            String name = String.valueOf(slot.getKey());
            EquipmentSlot equipmentSlot = switch (name) {
                case "helmet" -> EquipmentSlot.HEAD;
                case "chestplate" -> EquipmentSlot.CHEST;
                case "leggings" -> EquipmentSlot.LEGS;
                case "boots" -> EquipmentSlot.FEET;
                default -> throw new IllegalArgumentException("Unknown armor handler field 'consumption." + name + "'.");
            };
            consumption.put(equipmentSlot, readArmorsMultiplier("consumption." + name, slot.getValue()));
        }

        return consumption;
    }

    private static Predicate<MobEffectInstance> readArmorsPredicate(Context context, @Nullable Object value) {
        if (!(value instanceof Function)) {
            throw new IllegalArgumentException("Armor handler field 'canCureEffect' must be a function.");
        }

        ArmorsHandler handler = (ArmorsHandler) context.jsToJava(value, TypeInfo.of(ArmorsHandler.class));
        return handler::apply;
    }

    private static int readElytraRocketDuration(@Nullable Object value) {
        return (int) KubeJSIntegers.requireInRange(value, "Armor handler field 'elytraRocketDuration'", 0, 255);
    }

    private static float readArmorsMultiplier(String field, @Nullable Object value) {
        if (!(value instanceof Number number) || !GasConsumptionMath.isNonNegativeFinite(number.doubleValue()) || !Float.isFinite(number.floatValue())) {
            throw new IllegalArgumentException("Armor handler field '" + field + "' must be a finite, non-negative number representable as a float, got " + value + '.');
        }

        return number.floatValue();
    }

    private static long readGasReleaseInteger(String field, @Nullable Object value, long maximum) {
        if (!(value instanceof Number number)) {
            throw new IllegalArgumentException("Gas release handler field '" + field + "' must be a finite integer in [1, " + maximum + "]; got " + value + '.');
        }

        double amount = number.doubleValue();
        if (!Double.isFinite(amount) || amount < 1 || amount > maximum || amount != Math.rint(amount)) {
            throw new IllegalArgumentException("Gas release handler field '" + field + "' must be a finite integer in [1, " + maximum + "]; got " + value + '.');
        }

        return (long) amount;
    }
}
