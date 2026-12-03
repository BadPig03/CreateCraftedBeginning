package net.ty.createcraftedbeginning.platform.access.client;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.world.entity.EquipmentSlot;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface HumanoidArmorLayerAccess {
    @SuppressWarnings("EmptyMethod")
    HumanoidModel<?> ccb$getInnerModel();

    @SuppressWarnings("EmptyMethod")
    HumanoidModel<?> ccb$getOuterModel();

    @SuppressWarnings("EmptyMethod")
    TextureAtlas ccb$getArmorTrimAtlas();

    @SuppressWarnings("EmptyMethod")
    void ccb$setPartVisibility(HumanoidModel<?> model, EquipmentSlot slot);
}
