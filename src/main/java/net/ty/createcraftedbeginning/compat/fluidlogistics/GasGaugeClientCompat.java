package net.ty.createcraftedbeginning.compat.fluidlogistics;

import com.yision.fluidlogistics.api.factorygauge.client.FactoryGaugeClient;
import com.yision.fluidlogistics.api.factorygauge.client.FactoryGaugeModelSet;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.CCBAPI;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasGaugeClientCompat {
    private GasGaugeClientCompat() {
    }

    public static void registerModels() {
        FactoryGaugeClient.registerModels(FluidLogisticsGaugeCompat.GAUGE_ID, FactoryGaugeModelSet.fromRoot(CCBAPI.asResource("block/gas_factory_gauge")));
    }
}
