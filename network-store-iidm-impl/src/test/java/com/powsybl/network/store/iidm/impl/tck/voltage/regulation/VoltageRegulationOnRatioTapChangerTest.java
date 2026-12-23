/**
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.powsybl.network.store.iidm.impl.tck.voltage.regulation;

import com.powsybl.iidm.network.Network;
import com.powsybl.iidm.network.RatioTapChanger;
import com.powsybl.iidm.network.TwoWindingsTransformer;
import com.powsybl.iidm.network.tck.voltage.regulation.AbstractVoltageRegulationOnRatioTapChangerTest;
import com.powsybl.iidm.network.test.BatteryNetworkFactory;
import com.powsybl.network.store.iidm.impl.tck.VoltageRegulationTestUtils;
import org.junit.jupiter.api.Test;

import static com.powsybl.iidm.network.test.BatteryNetworkFactory.VLGEN;

/**
 * @author Etienne Homer <etienne.homer at rte-france.com>
 */
class VoltageRegulationOnRatioTapChangerTest extends AbstractVoltageRegulationOnRatioTapChangerTest {
    @Override
    public void shouldThrowExceptionOnRemoveTerminalOnMultiVariant() {
        // network store iidm implementation supports structure modification in variants. Should not throw exception.
    }

    @Test
    void testVoltageRegulationInMultiVariants() {
        Network network = BatteryNetworkFactory.create();
        TwoWindingsTransformer transformer = network.getSubstation("P1").newTwoWindingsTransformer()
            .setId("variantTransformer")
            .setVoltageLevel1(VLGEN)
            .setVoltageLevel2(VLGEN)
            .setConnectableBus1("NGEN")
            .setConnectableBus2("NGEN")
            .setR(1)
            .setX(2)
            .add();
        RatioTapChanger tapChanger = transformer.newRatioTapChanger()
            .setTapPosition(0)
            .setLoadTapChangingCapabilities(true)
            .beginStep()
                .setRho(0.9)
                .endStep()
            .add();
        VoltageRegulationTestUtils.assertVoltageRegulationInMultiVariants(network, tapChanger, network.getBattery("BAT").getTerminal());
    }
}
