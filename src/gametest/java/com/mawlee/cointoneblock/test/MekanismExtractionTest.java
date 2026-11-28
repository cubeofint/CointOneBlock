package com.mawlee.cointoneblock.test;

import com.mawlee.cointoneblock.compat.GasStorage;
import mekanism.api.Action;
import mekanism.api.chemical.gas.IGasHandler;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;

final class MekanismExtractionTest {
    static void verify(GameTestHelper helper, GasStorage storage) {
        var capability = CapabilityManager.get(new CapabilityToken<IGasHandler>() {});
        IGasHandler handler = storage.capability(capability).orElseThrow(() -> new IllegalStateException("Missing gas capability"));
        var extracted = handler.extractChemical(0, 300, Action.SIMULATE);
        helper.assertTrue(extracted.getAmount() == 300 && handler.getChemicalInTank(0).getAmount() == 1000, "Simulated extraction mutated storage");
        extracted = handler.extractChemical(0, 300, Action.EXECUTE);
        helper.assertTrue(extracted.getAmount() == 300 && handler.getChemicalInTank(0).getAmount() == 700, "Gas extraction is incorrect");
        helper.assertTrue(handler.insertChemical(0, extracted, Action.EXECUTE).getAmount() == 300, "Gas insertion was accepted");
        extracted.setAmount(6000);
        helper.assertTrue(handler.getChemicalInTank(0).getAmount() == 700, "Extracted gas aliases internal storage");
    }
}
