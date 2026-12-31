/**
 * Copyright (c) 2019, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.powsybl.network.store.iidm.impl;

import com.powsybl.commons.extensions.Extension;
import com.powsybl.iidm.network.*;
import com.powsybl.iidm.network.extensions.ConnectablePosition;
import com.powsybl.iidm.network.regulation.RegulationMode;
import com.powsybl.iidm.network.regulation.VoltageRegulation;
import com.powsybl.iidm.network.regulation.VoltageRegulationHolder;
import com.powsybl.network.store.model.*;

/**
 * @author Geoffroy Jamgotchian <geoffroy.jamgotchian at rte-france.com>
 * @author Etienne Homer <etienne.homer at rte-france.com>
 */
public class VscConverterStationImpl extends AbstractRegulatingInjection<VscConverterStation, VscConverterStationAttributes> implements VscConverterStation, ReactiveLimitsOwner {

    public VscConverterStationImpl(NetworkObjectIndex index, Resource<VscConverterStationAttributes> resource) {
        super(index, resource);
    }

    static VscConverterStationImpl create(NetworkObjectIndex index, Resource<VscConverterStationAttributes> resource) {
        return new VscConverterStationImpl(index, resource);
    }

    @Override
    protected VscConverterStation getInjection() {
        return this;
    }

    @Override
    public HvdcType getHvdcType() {
        return HvdcType.VSC;
    }

    @Override
    protected Class<? extends VoltageRegulationHolder<?>> getHolderClass() {
        return VscConverterStation.class;
    }

    @Override
    public double getLocalTargetV() {
        return getResource().getAttributes().getLocalTargetV();
    }

    @Override
    public VscConverterStation setLocalTargetV(double targetV) {
        ValidationUtil.checkDoublePositive(this, targetV, "targetV");
        ValidationUtil.checkLocalTargetQandV(this,
            VscConverterStation.class,
            targetV,
            this.getLocalTargetQ(),
            getVoltageRegulation(),
            getNetwork().getMinValidationLevel(),
            getNetwork().getReportNodeContext().getReportNode());
        double oldValue = getResource().getAttributes().getLocalTargetV();
        if (Double.compare(targetV, oldValue) != 0) {
            updateResource(res -> res.getAttributes().setLocalTargetV(targetV),
                "localTargetV", oldValue, targetV);
        }
        return this;
    }

    @Override
    public double getLocalTargetQ() {
        return getResource().getAttributes().getLocalTargetQ();
    }

    @Override
    public VscConverterStation setLocalTargetQ(double targetQ) {
        ValidationUtil.checkLocalTargetQandV(this,
            VscConverterStation.class,
            this.getLocalTargetV(),
            targetQ,
            getVoltageRegulation(),
            getNetwork().getMinValidationLevel(),
            getNetwork().getReportNodeContext().getReportNode());
        double oldValue = getResource().getAttributes().getLocalTargetQ();
        if (Double.compare(targetQ, oldValue) != 0) {
            updateResource(res -> res.getAttributes().setLocalTargetQ(targetQ),
                "localTargetQ", oldValue, targetQ);
        }
        return this;
    }

    @Override
    public float getLossFactor() {
        return getResource().getAttributes().getLossFactor();
    }

    @Override
    public VscConverterStation setLossFactor(float lossFactor) {
        ValidationUtil.checkLossFactor(this, lossFactor, getNetwork().getMinValidationLevel(), getNetwork().getReportNodeContext().getReportNode());
        float oldValue = getResource().getAttributes().getLossFactor();
        if (lossFactor != oldValue) {
            updateResource(res -> res.getAttributes().setLossFactor(lossFactor),
                "lossFactor", oldValue, lossFactor);
        }
        return this;
    }

    @Override
    public void setReactiveLimits(ReactiveLimitsAttributes reactiveLimits) {
        ReactiveLimitsAttributes oldValue = getResource().getAttributes().getReactiveLimits();
        updateResource(res -> res.getAttributes().setReactiveLimits(reactiveLimits),
            "reactiveLimits", oldValue, reactiveLimits);
    }

    @Override
    public ReactiveLimits getReactiveLimits() {
        ReactiveLimitsAttributes reactiveLimitsAttributes = getResource().getAttributes().getReactiveLimits();
        if (reactiveLimitsAttributes.getKind() == ReactiveLimitsKind.CURVE) {
            return new ReactiveCapabilityCurveImpl((ReactiveCapabilityCurveAttributes) reactiveLimitsAttributes, this);
        } else {
            return new MinMaxReactiveLimitsImpl((MinMaxReactiveLimitsAttributes) reactiveLimitsAttributes, this);
        }
    }

    @Override
    public <L extends ReactiveLimits> L getReactiveLimits(Class<L> type) {
        ReactiveLimits reactiveLimits = getReactiveLimits();
        if (type == null) {
            throw new IllegalArgumentException("type is null");
        }
        if (type.isInstance(reactiveLimits)) {
            return type.cast(reactiveLimits);
        } else {
            throw new ValidationException(this, "incorrect reactive limits type "
                    + type.getName() + ", expected " + reactiveLimits.getClass());
        }
    }

    @Override
    public ReactiveCapabilityShapeAdder newReactiveCapabilityShape() {
        throw new UnsupportedOperationException("Reactive capability shape feature not implemented yet");
    }

    @Override
    public ReactiveCapabilityCurveAdder newReactiveCapabilityCurve() {
        return new ReactiveCapabilityCurveAdderImpl<>(this);
    }

    @Override
    public MinMaxReactiveLimitsAdder newMinMaxReactiveLimits() {
        return new MinMaxReactiveLimitsAdderImpl<>(this, this);
    }

    @Override
    public void remove() {
        HvdcLine hvdcLine = getHvdcLine(); // For optimization
        if (hvdcLine != null) {
            throw new ValidationException(this, "Impossible to remove this converter station (still attached to '" + hvdcLine.getId() + "')");
        }
        var resource = getResource();
        for (Terminal terminal : getTerminals()) {
            ((TerminalImpl<?>) terminal).removeAsRegulatingPoint();
            ((TerminalImpl<?>) terminal).getReferrerManager().notifyOfRemoval();
        }
        removeVoltageRegulationWithoutValidation();
        index.notifyBeforeRemoval(this);
        // invalidate calculated buses before removal otherwise voltage levels won't be accessible anymore for topology invalidation!
        invalidateCalculatedBuses(getTerminals());
        index.removeVscConverterStation(resource.getId());
        index.notifyAfterRemoval(resource.getId());
    }

    @Override
    public HvdcLine getHvdcLine() {
        // TODO: to optimize later on, this won't work with a lot of HVDC lines
        return index.getHvdcLines()
            .stream()
            .filter(hvdcLine -> hvdcLine.getConverterStation1().getId().equals(getId())
                || hvdcLine.getConverterStation2().getId().equals(getId()))
            .findFirst()
            .orElse(null);
    }

    @Override
    public <E extends Extension<VscConverterStation>> boolean removeExtension(Class<E> type) {
        super.removeExtension(type);
        if (type.isAssignableFrom(ConnectablePosition.class)) {
            var resource = getResource();
            if (resource.getAttributes().getPosition() != null) {
                updateResourceWithoutNotification(res -> res.getAttributes().setPosition(null));
                return true;
            }
            return false;
        }
        return false;
    }

    @Deprecated(forRemoval = true, since = "7.4.0")
    @Override
    public boolean isVoltageRegulatorOn() {
        return this.isRegulatingWithMode(RegulationMode.VOLTAGE);
    }

    @Deprecated(forRemoval = true, since = "7.4.0")
    @Override
    public VscConverterStationImpl setVoltageRegulatorOn(boolean voltageRegulatorOn) {
        boolean oldValue = isRegulating();
        VoltageRegulation voltageRegulation = getVoltageRegulation();
        if (voltageRegulation != null) {
            voltageRegulation.setMode(RegulationMode.VOLTAGE);
            voltageRegulation.setRegulating(voltageRegulatorOn);
        } else {
            newVoltageRegulation().withMode(RegulationMode.VOLTAGE).withRegulating(voltageRegulatorOn).build();
        }
        String variantId = index.getNetwork().getVariantManager().getWorkingVariantId();
        index.notifyUpdate(this, "voltageRegulatorOn", variantId, oldValue, voltageRegulatorOn);
        return this;
    }

    @Deprecated(forRemoval = true, since = "7.4.0")
    @Override
    public double getVoltageSetpoint() {
        return this.getRegulatingTargetV();
    }

    @Deprecated(forRemoval = true, since = "7.4.0")
    @Override
    public VscConverterStationImpl setVoltageSetpoint(double voltageSetpoint) {
        double oldValue;
        VoltageRegulation voltageRegulation = getVoltageRegulation();
        if (voltageRegulation != null && isWithMode(RegulationMode.VOLTAGE) && hasRegulatingTerminal()) {
            oldValue = voltageRegulation.getTargetValue();
            voltageRegulation.setTargetValue(voltageSetpoint);
        } else {
            oldValue = getLocalTargetV();
            setLocalTargetV(voltageSetpoint);
        }
        String variantId = index.getNetwork().getVariantManager().getWorkingVariantId();
        index.notifyUpdate(this, "voltageSetpoint", variantId, oldValue, voltageSetpoint);
        return this;
    }

    @Deprecated(forRemoval = true, since = "7.4.0")
    @Override
    public double getReactivePowerSetpoint() {
        return this.getRegulatingTargetQ();
    }

    @Deprecated(forRemoval = true, since = "7.4.0")
    @Override
    public VscConverterStationImpl setReactivePowerSetpoint(double reactivePowerSetpoint) {
        double oldValue;
        VoltageRegulation voltageRegulation = getVoltageRegulation();
        if (voltageRegulation != null && isWithMode(RegulationMode.REACTIVE_POWER) && hasRegulatingTerminal()) {
            oldValue = voltageRegulation.getTargetValue();
            // reactivePowerSetpoint is defined in the generator sign convention, but the voltage regulation targetValue is defined in the load sign convention.
            voltageRegulation.setTargetValue(-reactivePowerSetpoint);
        } else {
            oldValue = this.getLocalTargetQ();
            this.setLocalTargetQ(reactivePowerSetpoint);
        }
        String variantId = index.getNetwork().getVariantManager().getWorkingVariantId();
        index.notifyUpdate(this, "reactivePowerSetpoint", variantId, oldValue, reactivePowerSetpoint);
        return this;
    }

    @Deprecated(forRemoval = true, since = "7.4.0")
    @Override
    public VscConverterStation setRegulatingTerminal(Terminal regulatingTerminal) {
        ValidationUtil.checkRegulatingTerminal(this, regulatingTerminal, getNetwork());
        Terminal oldValue = null;
        VoltageRegulation voltageRegulation = getVoltageRegulation();
        if (voltageRegulation != null) {
            oldValue = voltageRegulation.getTerminal();
            double targetValue = isWithMode(RegulationMode.VOLTAGE) ? getRegulatingTargetV() : -getRegulatingTargetQ();
            voltageRegulation.setTerminal(regulatingTerminal, targetValue);
        } else {
            newVoltageRegulation()
                .withMode(RegulationMode.VOLTAGE)
                .withTerminal(regulatingTerminal)
                .withRegulating(false)
                .build();
        }
        index.notifyUpdate(this, "regulatingTerminal", index.getNetwork().getVariantManager().getWorkingVariantId(), oldValue, regulatingTerminal);
        return this;
    }
}
