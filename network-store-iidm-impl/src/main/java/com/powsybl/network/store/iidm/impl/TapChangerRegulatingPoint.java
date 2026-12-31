/**
 * Copyright (c) 2025, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.powsybl.network.store.iidm.impl;

import com.powsybl.commons.report.ReportNode;
import com.powsybl.iidm.network.Terminal;
import com.powsybl.network.store.model.Attributes;
import com.powsybl.network.store.model.RegulatingPointAttributes;
import com.powsybl.network.store.model.VoltageRegulationNetworkStoreAttributes;

import java.util.function.Function;

/**
 * @author Etienne Lesot <etienne.lesot at rte-france.com>
 */
public final class TapChangerRegulatingPoint<T extends RegulatingPointAttributes> extends AbstractRegulatingPoint<T> {
    private final AbstractTapChanger tapChanger;

    public TapChangerRegulatingPoint(NetworkObjectIndex index, AbstractTapChanger tapChanger,
                                     Function<Attributes, T> attributesGetter,
                                     String notificationAttribute) {
        super(index, attributesGetter, notificationAttribute);
        this.tapChanger = tapChanger;
    }

    @Override
    public T getAttributes() {
        var attributes = tapChanger.getAttributes();
        return attributes == null ? null : attributesGetter.apply(attributes);
    }

    @Override
    String getNotificationPrefix() {
        return tapChanger.getTapChangerAttribute() + ".";
    }

    @Override
    protected AbstractIdentifiableImpl<?, ?> getIdentifiable() {
        return tapChanger.getTransformer();
    }

    @Override
    protected void resetRegulatingAndRegulationMode(Terminal regulatingTerminal, Terminal localTerminal, ReportNode reportNode) {
        // no reset needed on regulation mode
        // (as in the powsybl-core in-memory implementation, these resets are not notified)
        getIdentifiable().updateResourceWithoutNotification(res -> getAttributes().setRegulating(false));
        if (getAttributes() instanceof VoltageRegulationNetworkStoreAttributes voltageRegulationNetworkStoreAttributes) {
            getIdentifiable().updateResourceWithoutNotification(res -> voltageRegulationNetworkStoreAttributes.setTargetValue(Double.NaN));
        }
    }
}
