package net.ty.createcraftedbeginning.content.airtights.balloon;

import com.simibubi.create.AllEntityTypes;
import com.simibubi.create.content.logistics.box.PackageEntity;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.box.PackageStyles;
import com.simibubi.create.content.logistics.box.PackageStyles.PackageStyle;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.gas.visual.GasUnitFormat;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import net.ty.createcraftedbeginning.registry.gas.CCBGases;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.lang.ref.WeakReference;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class BalloonItem extends PackageItem {
    private static final double MIN_RELEASE_VELOCITY = 0.1;
    private static final ResourceLocation END_VISIT_ADVANCEMENT = ResourceLocation.withDefaultNamespace("story/enter_the_end");

    private final boolean rare;

    public BalloonItem(Properties properties, PackageStyle style, boolean rare) {
        super(properties, style);
        this.rare = rare;
        PackageStyles.ALL_BOXES.remove(this);
        PackageStyles.STANDARD_BOXES.remove(this);
        PackageStyles.RARE_BOXES.remove(this);
        if (rare) {
            BalloonStyles.RARE_BALLOONS.add(this);
            return;
        }

        BalloonStyles.REGULAR_BALLOONS.add(this);
    }

    public static boolean containsGas(ItemStack stack) {
        return getGasAmount(stack) > 0;
    }

    public static boolean isBalloon(ItemStack stack) {
        return stack.getItem() instanceof BalloonItem;
    }

    public static BalloonContents getContentsOfBalloon(ItemStack stack) {
        if (!isBalloon(stack)) {
            return BalloonContents.EMPTY;
        }

        BalloonContents mixed = stack.get(CCBDataComponents.BALLOON_MIXTURE);
        if (mixed != null) {
            return mixed;
        }

        GasStack single = stack.getOrDefault(CCBDataComponents.BALLOON_GAS, GasStack.EMPTY);
        if (single.isEmpty()) {
            return BalloonContents.EMPTY;
        }

        return new BalloonContents(List.of(single));
    }

    public static void setContents(ItemStack stack, BalloonContents contents) {
        if (!isBalloon(stack)) {
            return;
        }

        if (!contents.isMixed()) {
            setGas(stack, contents.singleGas());
            return;
        }

        stack.remove(CCBDataComponents.BALLOON_GAS);
        stack.set(CCBDataComponents.BALLOON_MIXTURE, contents);
    }

    public static GasStack getGas(ItemStack stack) {
        if (!isBalloon(stack)) {
            return GasStack.EMPTY;
        }

        GasStack gas = stack.getOrDefault(CCBDataComponents.BALLOON_GAS, GasStack.EMPTY);
        if (gas.isEmpty()) {
            return GasStack.EMPTY;
        }

        return gas.copy();
    }

    public static void setGas(ItemStack stack, GasStack gas) {
        if (!isBalloon(stack)) {
            return;
        }

        stack.remove(CCBDataComponents.BALLOON_MIXTURE);
        if (gas.isEmpty()) {
            stack.remove(CCBDataComponents.BALLOON_GAS);
            return;
        }

        stack.set(CCBDataComponents.BALLOON_GAS, gas.copy());
    }

    public static float getHookDistance(ItemStack balloon) {
        if (!(balloon.getItem() instanceof BalloonItem balloonItem)) {
            return 1;
        }

        return balloonItem.style.riggingOffset() / 16.0F;
    }

    public static float getBoxDistance(ItemStack balloon) {
        if (!(balloon.getItem() instanceof BalloonItem balloonItem)) {
            return 1;
        }

        return 0.6875F + (balloonItem.style.width() - 12) / 32.0F;
    }

    static long getGasAmount(ItemStack stack) {
        if (!isBalloon(stack)) {
            return 0;
        }

        BalloonContents mixed = stack.get(CCBDataComponents.BALLOON_MIXTURE);
        if (mixed != null) {
            return mixed.amount();
        }

        return stack.getOrDefault(CCBDataComponents.BALLOON_GAS, GasStack.EMPTY).getAmount();
    }

    private static void awardRelease(@Nullable Player player, Level level, ItemStack balloon) {
        if (!(player instanceof ServerPlayer serverPlayer) || level.dimension() != Level.OVERWORLD || getContentsOfBalloon(balloon).gases().stream().noneMatch(gas -> gas.is(CCBGases.ETHEREAL_AIR))) {
            return;
        }

        MinecraftServer server = serverPlayer.getServer();
        if (server == null) {
            return;
        }

        AdvancementHolder endVisit = server.getAdvancements().get(END_VISIT_ADVANCEMENT);
        if (endVisit == null || !serverPlayer.getAdvancements().getOrStartProgress(endVisit).isDone()) {
            return;
        }

        CCBAdvancements.MINTY_FIREWORKS.awardTo(serverPlayer);
    }

    private static Vec3 placementPoint(UseOnContext context, float height, float radius) {
        Vec3 point = context.getClickLocation();
        Direction face = context.getClickedFace();
        if (face == Direction.DOWN) {
            return point.subtract(0, height + 0.25F, 0);
        }

        if (face.getAxis().isHorizontal()) {
            return point.add(Vec3.atLowerCornerOf(face.getNormal()).scale(radius));
        }

        return point;
    }

    @Override
    public String getDescriptionId() {
        if (rare) {
            return "item." + CCBAPI.MOD_ID + ".rare_balloon";
        }

        return "item." + CCBAPI.MOD_ID + ".balloon";
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        for (GasStack gas : getContentsOfBalloon(stack).gases()) {
            tooltip.add(gas.getHoverName().copy().append(" ").append(GasUnitFormat.amount(gas.getAmount()).component()).withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        if (player != null && player.isShiftKeyDown()) {
            return open(level, player, context.getHand()).getResult();
        }

        ItemStack balloon = context.getItemInHand();
        long gasAmount = getGasAmount(balloon);
        float baseHeight = getHeight(balloon);
        float baseRadius = getWidth(balloon) / 2;
        Set<BlockPos> sampled = new HashSet<>();
        BlockPos samplePos = BlockPos.containing(context.getClickLocation());
        float height;
        float radius;
        Vec3 point;
        while (true) {
            if (!sampled.add(samplePos)) {
                return InteractionResult.FAIL;
            }

            float scale = BalloonWorldPhysics.of(gasAmount, BalloonPressureSemantics.ambientPressurePa(level, samplePos)).linearScale();
            height = baseHeight * scale;
            radius = baseRadius * scale;
            point = placementPoint(context, height, radius);
            BlockPos landingPos = BlockPos.containing(point);
            if (landingPos.equals(samplePos)) {
                break;
            }

            samplePos = landingPos;
        }

        AABB scanBox = new AABB(point, point).inflate(radius, 0, radius).expandTowards(0, height, 0);
        if (!level.getEntities(AllEntityTypes.PACKAGE.get(), scanBox, entity -> true).isEmpty()) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        PackageEntity entity = new PackageEntity(level, point.x, point.y, point.z);
        entity.setBox(balloon.copyWithCount(1));
        if (!level.addFreshEntity(entity)) {
            return InteractionResult.FAIL;
        }

        awardRelease(player, level, balloon);
        balloon.shrink(1);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int ticks) {
        if (level.isClientSide || !(entity instanceof Player player)) {
            return;
        }

        int duration = getUseDuration(stack, entity) - ticks;
        if (duration < 0) {
            return;
        }

        float velocity = getPackageVelocity(duration);
        if (velocity < MIN_RELEASE_VELOCITY) {
            return;
        }

        Vec3 motion = entity.getLookAngle().scale(velocity * 2);
        Vec3 point = entity.position().add(0, entity.getBoundingBox().getYsize() / 2, 0).add(motion);
        ItemStack released = stack.copyWithCount(1);
        PackageEntity balloon = new PackageEntity(level, point.x, point.y, point.z);
        balloon.setBox(released);
        balloon.setDeltaMovement(motion);
        balloon.tossedBy = new WeakReference<>(player);
        if (!level.addFreshEntity(balloon)) {
            return;
        }

        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.NEUTRAL, 0.5F, 0.5F);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        awardRelease(player, level, released);
    }

    @Override
    public InteractionResultHolder<ItemStack> open(Level level, Player player, InteractionHand hand) {
        ItemStack heldStack = player.getItemInHand(hand);
        if (isBalloon(heldStack)) {
            return InteractionResultHolder.fail(heldStack);
        }

        return super.open(level, player, hand);
    }
}
