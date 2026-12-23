/**
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.powsybl.network.store.iidm.impl.tck.voltage.regulation;

import com.powsybl.iidm.network.Network;
import com.powsybl.iidm.network.ShuntCompensator;
import com.powsybl.iidm.network.tck.voltage.regulation.AbstractVoltageRegulationOnShuntCompensatorTest;
import com.powsybl.iidm.network.test.BatteryNetworkFactory;
import com.powsybl.network.store.iidm.impl.tck.ExcludeTestsExtension;
import com.powsybl.network.store.iidm.impl.tck.VoltageRegulationTestUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * @author Etienne Homer <etienne.homer at rte-france.com>
 */
@ExtendWith(ExcludeTestsExtension.class)
class VoltageRegulationOnShuntCompensatorTest extends AbstractVoltageRegulationOnShuntCompensatorTest {

    @Override
    public void testRemoveTerminalOnMultiVariantThrowException() {
        // network store iidm implementation supports structure modification in variants. Should not throw exception.
    }

    @Override
    public void testMergeWithTerminalInMultiVariant() {
        // network store iidm implementation supports structure modification in variants. Should not throw exception.
    }

    @Test
    void testVoltageRegulationInMultiVariants() {
        Network network = BatteryNetworkFactory.create();
        ShuntCompensator shuntCompensator = createShuntCompensator(network);
        VoltageRegulationTestUtils.assertVoltageRegulationInMultiVariants(network, shuntCompensator, network.getBattery("BAT").getTerminal());
    }

    private ShuntCompensator createShuntCompensator(Network network) {
        return network.getVoltageLevel("VLGEN").newShuntCompensator()
            .setId("variantShunt")
            .setBus("NGEN")
            .setConnectableBus("NGEN")
            .setSectionCount(1)
            .setLocalTargetV(25)
            .newLinearModel()
                .setBPerSection(5)
                .setMaximumSectionCount(10)
                .add()
            .add();
    }
}
