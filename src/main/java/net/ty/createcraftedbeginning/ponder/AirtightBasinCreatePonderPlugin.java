package net.ty.createcraftedbeginning.ponder;

import com.simibubi.create.Create;
import com.simibubi.create.infrastructure.ponder.scenes.ProcessingScenes;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightBasinCreatePonderPlugin implements PonderPlugin {
    @Override
    public String getModId() {
        return Create.ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        ResourceLocation basin = CCBBlocks.AIRTIGHT_BASIN_BLOCK.getId();
        helper.addStoryBoard(basin, "basin", ProcessingScenes::basin).orderAfter(CCBAPI.MOD_ID, "airflow_precipitation");
        helper.addStoryBoard(basin, "mechanical_mixer/mixing", ProcessingScenes::mixing).orderAfter("basin");
        helper.addStoryBoard(basin, "mechanical_press/compacting", ProcessingScenes::compacting).orderAfter("mechanical_mixer");
    }
}
