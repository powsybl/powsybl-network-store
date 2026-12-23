/**
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.powsybl.network.store.iidm.impl.tck.voltage.regulation.backward.compatibility;

import com.powsybl.iidm.network.tck.voltage.regulation.backward.compatibility.AbstractVoltageRegulationBackwardCompatibilityOnVoltageSourceConverterTest;
import org.junit.jupiter.api.Disabled;

/**
 * Voltage source converters belong to the detailed DC network model, which is not implemented
 * in the network store yet.
 *
 * @author Etienne Homer <etienne.homer at rte-france.com>
 */
@Disabled("The detailed DC network model is not implemented in the network store")
class VoltageRegulationBackwardCompatibilityOnVoltageSourceConverterTest extends AbstractVoltageRegulationBackwardCompatibilityOnVoltageSourceConverterTest {
}
