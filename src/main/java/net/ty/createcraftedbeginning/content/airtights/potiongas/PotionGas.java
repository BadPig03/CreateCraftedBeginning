package net.ty.createcraftedbeginning.content.airtights.potiongas;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FastColor.ARGB32;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasBuilder;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.mixin.common.accessor.MobEffectInstanceAccessor;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.stream.StreamSupport;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class PotionGas extends Gas {
    public static final long GAS_PER_APPLICATION = 20;
    public static final long INSTANT_GAS_PER_APPLICATION = 100;
    public static final int INSTANT_COOLDOWN_TICKS = 40;
    public static final int MAX_TARGETS = 4;
    public static final int EFFECT_DURATION = 60;
    private static final int MAX_TRANSLATED_AMPLIFIER = 5;

    public PotionGas(GasBuilder builder) {
        super(builder);
    }

    public static @Nullable MobEffectInstance findReleaseEffect(GasStack stack) {
        return findReleaseEffect(getContents(stack));
    }

    public static @Nullable MobEffectInstance findReleaseEffect(PotionContents contents) {
        MobEffectInstance effect = singleReleaseEffect(contents);
        if (effect == null) {
            return null;
        }

        return copyEffect(effect);
    }

    public static boolean hasReleaseEffect(PotionContents contents) {
        return singleReleaseEffect(contents) != null;
    }

    public static boolean hasInstantReleaseEffect(GasStack stack) {
        MobEffectInstance effect = singleReleaseEffect(getContents(stack));
        return effect != null && effect.getEffect().value().isInstantenous();
    }

    public static boolean isSupportedEffect(MobEffectInstance effect) {
        return effect.getAmplifier() >= 0 && (effect.getEffect().value().isInstantenous() || !effect.isInfiniteDuration() && effect.getDuration() > 0);
    }

    private static PotionContents getContents(GasStack stack) {
        if (!(stack.getGasType() instanceof PotionGas)) {
            return PotionContents.EMPTY;
        }

        return stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
    }

    private static @Nullable MobEffectInstance singleReleaseEffect(PotionContents contents) {
        Iterator<MobEffectInstance> effects = contents.getAllEffects().iterator();
        if (!effects.hasNext()) {
            return null;
        }

        MobEffectInstance effect = effects.next();
        if (effects.hasNext() || !isSupportedEffect(effect)) {
            return null;
        }

        return effect;
    }

    @SuppressWarnings("DataFlowIssue")
    private static MobEffectInstance copyEffect(MobEffectInstance effect) {
        MobEffectInstance copy = new MobEffectInstance(effect);
        copy.copyBlendState(effect);
        MobEffectInstance hidden = ((MobEffectInstanceAccessor) effect).ccb$getHiddenEffect();
        if (hidden == null) {
            return copy;
        }

        ((MobEffectInstanceAccessor) copy).ccb$setHiddenEffect(copyEffect(hidden));
        return copy;
    }

    @Override
    public int getTint(GasStack stack) {
        MobEffectInstance effect = singleReleaseEffect(getContents(stack));
        if (effect == null) {
            return super.getTint(stack);
        }

        return ARGB32.color(ARGB32.alpha(getTint()), effect.getEffect().value().getColor());
    }

    @Override
    public Component getName(GasStack stack) {
        MutableComponent effects = Component.empty();
        boolean first = true;
        for (MobEffectInstance effect : getContents(stack).getAllEffects()) {
            if (!first) {
                effects.append(CCBLang.translateDirect("potion_gas.effect_separator"));
            }

            first = false;
            MutableComponent name = Component.translatable(effect.getDescriptionId());
            int amplifier = effect.getAmplifier();
            if (amplifier > MAX_TRANSLATED_AMPLIFIER) {
                name.append(" ").append(String.valueOf((long) amplifier + 1));
            }
            else if (amplifier > 0) {
                name.append(" ").append(Component.translatable("potion.potency." + amplifier));
            }

            effects.append(name);
        }

        if (first) {
            effects = CCBLang.translateDirect("potion_gas.no_effect");
        }
        return CCBLang.translateDirect("potion_gas.named", super.getName(stack), effects);
    }

    @Override
    public List<Component> getTooltip(GasStack stack) {
        PotionContents contents = getContents(stack);
        if (!contents.hasEffects()) {
            return List.of();
        }

        if (!hasReleaseEffect(contents)) {
            return List.of(CCBLang.translateDirect("potion_gas.unsupported_effect").withStyle(ChatFormatting.RED));
        }

        return List.of();
    }

    public GasStack createStack(long amount, PotionContents contents) {
        if (amount <= 0) {
            return GasStack.EMPTY;
        }

        Optional<Holder<Potion>> basePotion = contents.potion();
        int baseEffectCount = basePotion.map(potion -> potion.value().getEffects().size()).orElse(0);
        List<MobEffectInstance> customEffects = StreamSupport.stream(contents.getAllEffects().spliterator(), false).skip(baseEffectCount).map(PotionGas::copyEffect).toList();
        GasStack stack = new GasStack(this, amount);
        stack.set(DataComponents.POTION_CONTENTS, new PotionContents(basePotion, contents.customColor(), customEffects));
        return stack;
    }
}
