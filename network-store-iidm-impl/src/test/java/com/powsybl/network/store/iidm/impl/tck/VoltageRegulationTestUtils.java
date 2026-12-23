/**
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.powsybl.network.store.iidm.impl.tck;

import com.powsybl.iidm.network.Network;
import com.powsybl.iidm.network.RatioTapChanger;
import com.powsybl.iidm.network.Terminal;
import com.powsybl.iidm.network.VariantManager;
import com.powsybl.iidm.network.VariantManagerConstants;
import com.powsybl.iidm.network.regulation.RegulationMode;
import com.powsybl.iidm.network.regulation.VoltageRegulation;
import com.powsybl.iidm.network.regulation.VoltageRegulationHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Etienne Homer <etienne.homer at rte-france.com>
 */
public final class VoltageRegulationTestUtils {

    private VoltageRegulationTestUtils() {
    }

    public static void assertNewVoltageRegulationInMultiVariants(Network network, VoltageRegulationHolder<?> holder) {
        VariantManager variantManager = network.getVariantManager();
        holder.newVoltageRegulation()
                .withMode(RegulationMode.VOLTAGE)
                .withTargetValue(123)
                .withRegulating(false)
                .build();
        String variant1 = "variant1";
        variantManager.cloneVariant(VariantManagerConstants.INITIAL_VARIANT_ID, List.of(variant1));
        variantManager.setWorkingVariant(variant1);

        assertNotNull(holder.newVoltageRegulation().withSlope(1).withRegulating(false).build());
        assertVariant1Values(holder.getVoltageRegulation());

        variantManager.setWorkingVariant(VariantManagerConstants.INITIAL_VARIANT_ID);
        assertInitialVariantValues(holder.getVoltageRegulation());
    }

    public static void assertRemoveVoltageRegulationPerVariant(Network network, VoltageRegulationHolder<?> holder) {
        VariantManager variantManager = network.getVariantManager();
        assertNotNull(holder.getVoltageRegulation());

        String variant1 = "variant1";
        variantManager.cloneVariant(VariantManagerConstants.INITIAL_VARIANT_ID, List.of(variant1));
        variantManager.setWorkingVariant(variant1);
        assertNotNull(holder.getVoltageRegulation());
        holder.removeVoltageRegulation();
        assertNull(holder.getVoltageRegulation());

        variantManager.setWorkingVariant(VariantManagerConstants.INITIAL_VARIANT_ID);
        assertNotNull(holder.getVoltageRegulation());
        holder.removeVoltageRegulation();
        assertNull(holder.getVoltageRegulation());

        variantManager.setWorkingVariant(variant1);
        assertNull(holder.getVoltageRegulation());
    }

    public static void assertVoltageRegulationInMultiVariants(Network network, VoltageRegulationHolder<?> holder, Terminal remoteTerminal) {
        VariantManager variantManager = network.getVariantManager();
        Terminal otherTerminal = network.getBattery("BAT2").getTerminal();
        assertNull(holder.getVoltageRegulation());
        variantManager.cloneVariant(VariantManagerConstants.INITIAL_VARIANT_ID, List.of("variant1", "variant2"));

        variantManager.setWorkingVariant("variant1");
        holder.newVoltageRegulation()
            .withMode(RegulationMode.VOLTAGE)
            .withTerminal(remoteTerminal)
            .withTargetValue(120)
            .withTargetDeadband(10)
            .withRegulating(true)
            .build();

        variantManager.setWorkingVariant("variant2");
        assertNull(holder.getVoltageRegulation());
        holder.newVoltageRegulation()
            .withMode(RegulationMode.VOLTAGE)
            .withTerminal(otherTerminal)
            .withTargetValue(230)
            .withTargetDeadband(10)
            .withRegulating(true)
            .build();

        variantManager.setWorkingVariant("variant1");
        assertEquals(remoteTerminal, holder.getVoltageRegulation().getTerminal());
        assertEquals(120, holder.getVoltageRegulation().getTargetValue());
        holder.newVoltageRegulation()
            .withMode(RegulationMode.VOLTAGE)
            .withTerminal(otherTerminal)
            .withTargetValue(150)
            .withTargetDeadband(10)
            .withRegulating(true)
            .build();
        assertEquals(otherTerminal, holder.getVoltageRegulation().getTerminal());
        assertEquals(150, holder.getVoltageRegulation().getTargetValue());

        variantManager.setWorkingVariant("variant2");
        assertEquals(otherTerminal, holder.getVoltageRegulation().getTerminal());
        assertEquals(230, holder.getVoltageRegulation().getTargetValue());

        variantManager.setWorkingVariant("variant1");
        VoltageRegulation regulation = holder.getVoltageRegulation();
        if (holder instanceof RatioTapChanger) {
            regulation.setRegulating(false);
        }
        double localTargetValue = holder instanceof RatioTapChanger ? 150 : Double.NaN;
        regulation.setTerminal(null, localTargetValue);
        assertNull(holder.getVoltageRegulation().getTerminal());
        if (holder instanceof RatioTapChanger) {
            assertEquals(150, holder.getVoltageRegulation().getTargetValue());
        } else {
            assertTrue(Double.isNaN(holder.getVoltageRegulation().getTargetValue()));
        }

        variantManager.setWorkingVariant(VariantManagerConstants.INITIAL_VARIANT_ID);
        assertNull(holder.getVoltageRegulation());
        variantManager.setWorkingVariant("variant2");
        assertEquals(otherTerminal, holder.getVoltageRegulation().getTerminal());
        assertEquals(230, holder.getVoltageRegulation().getTargetValue());

        variantManager.setWorkingVariant("variant1");
        holder.removeVoltageRegulation();
        assertNull(holder.getVoltageRegulation());
        variantManager.setWorkingVariant("variant2");
        assertEquals(230, holder.getVoltageRegulation().getTargetValue());
    }

    private static void assertVariant1Values(VoltageRegulation voltageRegulation) {
        assertNotNull(voltageRegulation);
        assertNull(voltageRegulation.getMode());
        assertNull(voltageRegulation.getTerminal());
        assertTrue(Double.isNaN(voltageRegulation.getTargetValue()));
        assertTrue(Double.isNaN(voltageRegulation.getTargetDeadband()));
        assertEquals(1, voltageRegulation.getSlope());
        assertFalse(voltageRegulation.isRegulating());
    }

    private static void assertInitialVariantValues(VoltageRegulation voltageRegulation) {
        assertNotNull(voltageRegulation);
        assertEquals(RegulationMode.VOLTAGE, voltageRegulation.getMode());
        assertNull(voltageRegulation.getTerminal());
        assertEquals(123, voltageRegulation.getTargetValue());
        assertTrue(Double.isNaN(voltageRegulation.getTargetDeadband()));
        assertTrue(Double.isNaN(voltageRegulation.getSlope()));
        assertFalse(voltageRegulation.isRegulating());
    }
}
