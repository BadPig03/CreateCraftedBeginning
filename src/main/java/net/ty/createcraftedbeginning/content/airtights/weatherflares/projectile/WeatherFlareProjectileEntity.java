package net.ty.createcraftedbeginning.content.airtights.weatherflares.projectile;

import it.unimi.dsi.fastutil.doubles.DoubleDoubleImmutablePair;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.SynchedEntityData.Builder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;
import net.ty.createcraftedbeginning.api.weatherflares.VanillaWeatherFlareHandler;
import net.ty.createcraftedbeginning.api.weatherflares.WeatherFlare;
import net.ty.createcraftedbeginning.api.weatherflares.WeatherFlareContext;
import net.ty.createcraftedbeginning.api.weatherflares.WeatherFlareEffect;
import net.ty.createcraftedbeginning.api.weatherflares.WeatherFlareHandler;
import net.ty.createcraftedbeginning.api.weatherflares.WeatherFlareHandlers;
import net.ty.createcraftedbeginning.api.weatherflares.WeatherFlareQueries;
import net.ty.createcraftedbeginning.api.weatherflares.WeatherFlareResult;
import net.ty.createcraftedbeginning.gas.interaction.GasInteractionFeedback;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import net.ty.createcraftedbeginning.registry.CCBEntityTypes;
import net.ty.createcraftedbeginning.registry.CCBItems;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Objects;
import java.util.function.BooleanSupplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class WeatherFlareProjectileEntity extends AbstractHurtingProjectile implements ItemSupplier, IEntityWithComplexSpawn {
    static final int MAX_LIFE_TIME = 1800;
    private static final double MIN_DELTA_MOVEMENT_LENGTH = 0.01;
    private static final double MIN_DELTA_MOVEMENT_LENGTH_SQR = MIN_DELTA_MOVEMENT_LENGTH * MIN_DELTA_MOVEMENT_LENGTH;
    private static final double MIN_WEATHER_DURATION_RATIO = 0.01;
    private static final int MAX_WEATHER_DURATION_RATIO = 16;
    private static final float DEFAULT_SIZE = 0.25F;
    private static final float INERTIA = 0.95F;
    private static final int BLOCKS_PER_DURATION = 32;
    private static final int RECOVERY_RETRY_INTERVAL = 20;
    private static final EntityDataAccessor<Boolean> RECOVERING = SynchedEntityData.defineId(WeatherFlareProjectileEntity.class, EntityDataSerializers.BOOLEAN);

    private ItemStack itemStack;
    private int lifeTime;
    private double startY;
    private boolean copied;
    private boolean resolving;
    private int recoveryTicks;

    public WeatherFlareProjectileEntity(EntityType<WeatherFlareProjectileEntity> entityType, Level level) {
        super(entityType, level);
        accelerationPower = 0;
        itemStack = WeatherFlareProjectileSerialization.createDefaultItem();
    }

    public WeatherFlareProjectileEntity(Level level, ItemStack flareStack, double startY) {
        super(CCBEntityTypes.WEATHER_FLARE_PROJECTILE.get(), level);
        accelerationPower = 0;
        itemStack = flareStack.copyWithCount(1);
        this.startY = startY;
    }

    public static void build(EntityType.Builder<WeatherFlareProjectileEntity> builder) {
        builder.sized(DEFAULT_SIZE, DEFAULT_SIZE).eyeHeight(0);
    }

    @Override
    public void push(double x, double y, double z) {
    }

    @Override
    public boolean shouldRender(double x, double y, double z) {
        return true;
    }

    @Override
    public boolean canCollideWith(Entity entity) {
        return true;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    protected void defineSynchedData(Builder builder) {
        super.defineSynchedData(builder);
        builder.define(RECOVERING, false);
    }

    @Override
    public void tick() {
        if (isRemoved() || resolving) {
            return;
        }

        if (!WeatherFlareQueries.isValidFlare(itemStack)) {
            discard();
            return;
        }

        Level level = level();
        if (isRecovering()) {
            if (level.isClientSide || --recoveryTicks > 0) {
                return;
            }

            recoverItem();
            return;
        }

        super.tick();
        if (isRemoved() || resolving) {
            return;
        }

        if (isRecovering()) {
            setDeltaMovement(Vec3.ZERO);
            return;
        }

        if (level.isClientSide) {
            level.addParticle(ParticleTypes.END_ROD, getX(), getY() + 0.15, getZ(), 0, 0, 0);
            return;
        }

        if (getBlockY() >= level.getMaxBuildHeight()) {
            explode();
            return;
        }

        if (++lifeTime > MAX_LIFE_TIME) {
            destroy();
            return;
        }

        if (getDeltaMovement().lengthSqr() >= MIN_DELTA_MOVEMENT_LENGTH_SQR) {
            return;
        }

        explode();
    }

    @Override
    protected boolean shouldBurn() {
        return false;
    }

    @Nullable
    @Override
    protected ParticleOptions getTrailParticle() {
        return null;
    }

    @Override
    protected float getInertia() {
        return INERTIA;
    }

    @Override
    protected float getLiquidInertia() {
        return Mth.square(INERTIA);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag compoundTag) {
        super.addAdditionalSaveData(compoundTag);
        serialization().writeDisk(compoundTag, registryAccess());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compoundTag) {
        super.readAdditionalSaveData(compoundTag);
        restore(WeatherFlareProjectileSerialization.readDisk(compoundTag, registryAccess(), serialization()));
    }

    @Override
    public void writeSpawnData(RegistryFriendlyByteBuf buffer) {
        CompoundTag flight = new CompoundTag();
        super.addAdditionalSaveData(flight);
        serialization().writeSpawn(buffer, flight);
    }

    @Override
    public void readSpawnData(RegistryFriendlyByteBuf buffer) {
        CompoundTag flight = new CompoundTag();
        WeatherFlareProjectileSerialization state = WeatherFlareProjectileSerialization.readSpawn(buffer, flight);
        super.readAdditionalSaveData(flight);
        restore(state);
    }

    @Override
    public ItemStack getItem() {
        return itemStack.copy();
    }

    @Override
    protected void onHitEntity(EntityHitResult hitResult) {
        if (isRemoved() || isRecovering() || resolving) {
            return;
        }

        super.onHitEntity(hitResult);
        destroy();
    }

    @Override
    protected void onHitBlock(BlockHitResult hitResult) {
        if (isRemoved() || isRecovering() || resolving) {
            return;
        }

        super.onHitBlock(hitResult);
        destroy();
    }

    @Override
    public DoubleDoubleImmutablePair calculateHorizontalHurtKnockbackDirection(LivingEntity target, DamageSource damageSource) {
        Vec3 targetPosition = target.position();
        Vec3 sourcePosition = position();
        return DoubleDoubleImmutablePair.of(targetPosition.x - sourcePosition.x, targetPosition.z - sourcePosition.z);
    }

    public void setCopied(boolean copied) {
        this.copied = copied;
    }

    public boolean tryLaunch(BooleanSupplier payAmmunition) {
        if (resolving || isRemoved() || isAddedToLevel() || level().isClientSide) {
            return false;
        }

        boolean launched = false;
        resolving = true;
        try {
            launched = level().addFreshEntity(this) && !isRemoved() && payAmmunition.getAsBoolean();
            return launched;
        }
        finally {
            resolving = false;
            if (!launched && !isRemoved()) {
                discard();
            }
        }
    }

    private boolean isRecovering() {
        return entityData.get(RECOVERING);
    }

    private WeatherFlareProjectileSerialization serialization() {
        return new WeatherFlareProjectileSerialization(itemStack, lifeTime, startY, copied, isRecovering());
    }

    private void restore(WeatherFlareProjectileSerialization state) {
        itemStack = state.item();
        lifeTime = state.lifeTime();
        startY = state.startY();
        copied = state.copied();
        entityData.set(RECOVERING, state.recovering());
        recoveryTicks = 0;
        if (!state.recovering()) {
            return;
        }

        setDeltaMovement(Vec3.ZERO);
    }

    private void explode() {
        if (isRemoved() || isRecovering() || resolving || !(level() instanceof ServerLevel level)) {
            return;
        }

        if (!(itemStack.getItem() instanceof WeatherFlare flare)) {
            discard();
            return;
        }

        Vec3 flarePos = position();
        double weatherDurationRatio = Mth.clamp((flarePos.y - startY) / BLOCKS_PER_DURATION, MIN_WEATHER_DURATION_RATIO, MAX_WEATHER_DURATION_RATIO);
        WeatherFlareResult result;
        resolving = true;
        try {
            WeatherFlareEffect effect = flare.getWeatherEffect();
            if (effect == null) {
                result = VanillaWeatherFlareHandler.applyDirect(level, itemStack, weatherDurationRatio);
            }
            else {
                WeatherFlareHandler handler = WeatherFlareHandlers.resolve(level.dimension());
                if (handler == null || !handler.supports(level, flarePos, effect)) {
                    result = WeatherFlareResult.REJECTED;
                }
                else {
                    result = Objects.requireNonNull(handler.apply(new WeatherFlareContext(level, flarePos, effect, itemStack, weatherDurationRatio)), "Weather flare handler result must not be null.");
                }
            }
        }
        catch (RuntimeException | Error failure) {
            discard();
            throw failure;
        }
        finally {
            resolving = false;
        }
        if (!result.applied()) {
            destroy();
            if (getOwner() instanceof Player player) {
                GasInteractionFeedback.sendWarningFeedback(player, "gui.airtight_cannon.weather_not_applied");
            }
            return;
        }

        discard();
        grantAdvancements(result);
        level.explode(null, flarePos.x, flarePos.y, flarePos.z, 0, ExplosionInteraction.NONE);
    }

    private void grantAdvancements(WeatherFlareResult result) {
        if (!(getOwner() instanceof Player player)) {
            return;
        }

        if (result.clearedStorm() && itemStack.is(CCBItems.SUNNY_FLARE)) {
            CCBAdvancements.LOOKS_LIKE_THE_WEATHERS_CLEARING_UP.awardTo(player);
        }

        if (!result.anchoredStorm() || !itemStack.is(CCBItems.ANCHOR_FLARE) && !itemStack.is(CCBItems.THUNDERSTORM_FLARE)) {
            return;
        }

        CCBAdvancements.I_AM_THE_STORM_THAT_IS_APPROACHING.awardTo(player);
    }

    private void destroy() {
        Level level = level();
        if (level.isClientSide || isRemoved() || isRecovering() || resolving) {
            return;
        }

        if (copied) {
            Vec3 projectilePos = position();
            discard();
            level.explode(null, projectilePos.x, projectilePos.y, projectilePos.z, 0, ExplosionInteraction.NONE);
            return;
        }

        entityData.set(RECOVERING, true);
        setDeltaMovement(Vec3.ZERO);
        recoverItem();
    }

    private void recoverItem() {
        recoveryTicks = RECOVERY_RETRY_INTERVAL;
        resolving = true;
        try {
            if (!WeatherFlareRefund.deliver(level(), position(), itemStack.copy())) {
                return;
            }

            discard();
        }
        finally {
            resolving = false;
        }
    }
}
