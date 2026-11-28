package com.crazer.cointoneblock.test;

import com.crazer.cointoneblock.compat.GasStorage;
import com.crazer.cointoneblock.block.GasCloudBlockEntity;
import mekanism.api.Action;
import mekanism.api.chemical.gas.IGasHandler;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;

final class MekanismExtractionTest {
    static void extract(GameTestHelper helper, GasCloudBlockEntity cloud, long amount) {
        var capability = CapabilityManager.get(new CapabilityToken<IGasHandler>() {});
        var handler = cloud.getCapability(capability).orElseThrow(() -> new IllegalStateException("Missing world gas capability"));
        long before = handler.getChemicalInTank(0).getAmount();
        var simulated = handler.extractChemical(0, amount, Action.SIMULATE);
        helper.assertTrue(simulated.getAmount() == amount && handler.getChemicalInTank(0).getAmount() == before, "World gas simulation mutated storage");
        var extracted = handler.extractChemical(0, amount, Action.EXECUTE);
        helper.assertTrue(extracted.getAmount() == amount && handler.getChemicalInTank(0).getAmount() == before - amount, "World gas extraction failed");
        helper.assertTrue(handler.insertChemical(0, extracted, Action.EXECUTE).getAmount() == amount, "World gas accepted external insertion");
    }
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
