/**
 * Copyright (c) 2019, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.powsybl.network.store.iidm.impl;

import com.powsybl.iidm.network.*;
import com.powsybl.iidm.network.regulation.RegulationMode;
import com.powsybl.iidm.network.regulation.VoltageRegulation;
import com.powsybl.iidm.network.regulation.VoltageRegulationBuilder;
import com.powsybl.network.store.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * @author Geoffroy Jamgotchian <geoffroy.jamgotchian at rte-france.com>
 */
public class RatioTapChangerImpl extends AbstractTapChanger<TapChangerParent, RatioTapChangerImpl, RatioTapChangerAttributes> implements RatioTapChanger, Validable {

    private static final Logger LOGGER = LoggerFactory.getLogger(RatioTapChangerImpl.class);

    private final Function<Attributes, TapChangerParentAttributes> attributesGetter;

    public RatioTapChangerImpl(TapChangerParent parent, NetworkObjectIndex index, Function<Attributes, TapChangerParentAttributes> attributesGetter) {
        super(parent, index, "ratio tap changer", attributes -> ((RatioTapChangerAttributes) attributes).getVoltageRegulation(),
            "ratio" + parent.getTapChangerAttribute() + ".VoltageRegulation.Terminal");
        this.attributesGetter = Objects.requireNonNull(attributesGetter);
    }

    @Override
    protected RatioTapChangerAttributes getAttributes() {
        return getAttributes(getResource());
    }

    protected RatioTapChangerAttributes getAttributes(Resource<?> resource) {
        return attributesGetter.apply(resource.getAttributes()).getRatioTapChangerAttributes();
    }

    private VoltageRegulationNetworkStoreAttributes getVoltageRegulationAttributes() {
        RatioTapChangerAttributes attributes = getAttributes();
        return attributes == null ? null : attributes.getVoltageRegulation();
    }

    private VoltageRegulation.VoltageRegulationAttributes toVoltageRegulationAttributes(UnaryOperator<VoltageRegulation.VoltageRegulationAttributes> modifier) {
        VoltageRegulation voltageRegulation = getVoltageRegulation();
        return voltageRegulation != null ? modifier.apply(voltageRegulation.getAttributes()) : null;
    }

    @Override
    public VoltageRegulationBuilder newVoltageRegulation() {
        return new VoltageRegulationBuilderImpl(RatioTapChanger.class, parent, this, index.getNetwork(), this::createOrUpdateVoltageRegulation);
    }

    @Override
    public VoltageRegulation getVoltageRegulation() {
        if (getVoltageRegulationAttributes() == null) {
            return null;
        }
        return new VoltageRegulationImpl(index, this, RatioTapChanger.class, parent, regulatingPoint);
    }

    @Override
    public void removeVoltageRegulation() {
        VoltageRegulation oldVoltageRegulation = getVoltageRegulation();
        if (oldVoltageRegulation != null) {
            ((VoltageRegulationImpl) oldVoltageRegulation).onRemove();
        }
        if (getVoltageRegulationAttributes() != null) {
            getTransformer().updateResource(res -> getAttributes(res).setVoltageRegulation(null),
                    getTapChangerAttribute() + ".voltageRegulation", oldVoltageRegulation, null);
        }
    }

    @Override
    public Terminal getTerminal() {
        return null;
    }

    @Override
    public RatioTapChanger setLocalTargetV(double localTargetV) {
        // Same behavior as powsybl-core - not supported for ratio tap changers
        LOGGER.warn("Ignored operation, the local target voltage is not supported for ratio tap changer");
        return this;
    }

    private VoltageRegulation createOrUpdateVoltageRegulation(VoltageRegulation.VoltageRegulationAttributes coreAttributes) {
        if (getVoltageRegulationAttributes() == null) {
            VoltageRegulationNetworkStoreAttributes attributes = VoltageRegulationNetworkStoreAttributes.builder()
                .regulatingEquipmentId(getTransformer().getId())
                .regulatingResourceType(getTransformer().getResource().getType())
                .regulatingTapChangerType(getRegulatingTapChangerType())
                .localTerminal(null)
                .regulatingTerminal(TerminalRefUtils.getTerminalRefAttributes(coreAttributes.terminal()))
                .regulatedResourceType(coreAttributes.terminal() != null
                    ? ((AbstractIdentifiableImpl<?, ?>) coreAttributes.terminal().getConnectable()).getResource().getType()
                    : getTransformer().getResource().getType())
                .regulationMode(coreAttributes.mode() != null ? coreAttributes.mode().name() : null)
                .regulating(coreAttributes.isRegulating())
                .targetValue(coreAttributes.targetValue())
                .targetDeadband(coreAttributes.targetDeadband())
                .slope(coreAttributes.slope())
                .build();
            getTransformer().updateResource(res -> getAttributes(res).setVoltageRegulation(attributes),
                getTapChangerAttribute() + ".voltageRegulation", null, attributes);
            if (coreAttributes.terminal() != null) {
                ((TerminalImpl<?>) coreAttributes.terminal()).setAsRegulatingPoint(regulatingPoint);
                ((VoltageRegulationImpl) getVoltageRegulation()).registerOnTerminal();
            }
        } else {
            VoltageRegulationImpl voltageRegulation = (VoltageRegulationImpl) getVoltageRegulation();
            voltageRegulation.setVoltageRegulationAttributes(coreAttributes);
        }
        return getVoltageRegulation();
    }

    private RegulatingTapChangerType getRegulatingTapChangerType() {
        if (parent instanceof ThreeWindingsTransformerImpl.LegImpl leg) {
            return switch (leg.getSide()) {
                case ONE -> RegulatingTapChangerType.RATIO_TAP_CHANGER_SIDE_ONE;
                case TWO -> RegulatingTapChangerType.RATIO_TAP_CHANGER_SIDE_TWO;
                case THREE -> RegulatingTapChangerType.RATIO_TAP_CHANGER_SIDE_THREE;
            };
        }
        return RegulatingTapChangerType.RATIO_TAP_CHANGER;
    }

    @Override
    public RatioTapChangerImpl setLoadTapChangingCapabilities(boolean loadTapChangingCapabilities) {
        ValidationUtil.checkRatioTapChangerRegulation(parent, toVoltageRegulationAttributes(a -> a),
            loadTapChangingCapabilities,
            parent.getNetwork(), parent.getNetwork().getMinValidationLevel(), parent.getNetwork().getReportNodeContext().getReportNode());
        return super.setLoadTapChangingCapabilities(loadTapChangingCapabilities);
    }

    @Override
    public int getHighTapPosition() {
        var attributes = getAttributes();
        return attributes.getLowTapPosition() + attributes.getSteps().size() - 1;
    }

    @Override
    public int getStepCount() {
        return getAttributes().getSteps().size();
    }

    @Override
    public RatioTapChangerStep getStep(int tapPosition) {
        int tapPositionIndex = getTapPositionIndex(tapPosition);
        return new RatioTapChangerStepImpl(this, tapPositionIndex);
    }

    @Override
    public RatioTapChangerStepsReplacer stepsReplacer() {
        return new RatioTapChangerStepsReplacerImpl(this);
    }

    @Override
    public RatioTapChangerStep getCurrentStep() {
        var attributes = getAttributes();
        int tapPositionIndex = attributes.getTapPosition() - attributes.getLowTapPosition();
        return new RatioTapChangerStepImpl(this, tapPositionIndex);
    }

    @Override
    public RatioTapChangerStep getSolvedCurrentStep() {
        Integer solvedPosition = getAttributes().getSolvedTapPosition();
        if (solvedPosition == null) {
            return null;
        }
        return getStep(solvedPosition);
    }

    @Override
    public Optional<RatioTapChangerStep> getNeutralStep() {
        Integer relativeNeutralPosition = getRelativeNeutralPosition();
        return relativeNeutralPosition != null ? Optional.of(new RatioTapChangerStepImpl(this, relativeNeutralPosition)) : Optional.empty();
    }

    @Override
    protected Integer getRelativeNeutralPosition() {
        var steps = getAttributes().getSteps();
        for (int i = 0; i < steps.size(); i++) {
            TapChangerStepAttributes stepAttributes = steps.get(i);
            if (stepAttributes.getRho() == 1) {
                return i;
            }
        }
        return null;
    }

    @Override
    public void remove() {
        VoltageRegulation voltageRegulation = getVoltageRegulation();
        if (voltageRegulation != null) {
            ((VoltageRegulationImpl) voltageRegulation).onRemove();
        } else {
            regulatingPoint.remove();
        }
        parent.setRatioTapChanger(null);
    }

    @Override
    public boolean isRegulating() {
        VoltageRegulation voltageRegulation = getVoltageRegulation();
        return voltageRegulation != null && voltageRegulation.isRegulating();
    }

    protected String getTapChangerAttribute() {
        return "ratio" + parent.getTapChangerAttribute();
    }

    @Override
    public MessageHeader getMessageHeader() {
        return new DefaultMessageHeader("ratioTapChanger", parent.getTransformer().getId());
    }

    public static void validateStep(TapChangerStepAttributes step, TapChangerParent parent) {
        AbstractTapChanger.validateStep(step, parent);
    }

    // equals and hashCode are overridden to ensure correct behavior of the RatioTapChanger
    // in hash table-based collections (e.g., HashSet, HashMap). Without these overrides, the default
    // implementations include this.attributesGetter, which can lead to incorrect behavior in
    // hash-based collections by affecting instance identification, retrieval and removal.
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        RatioTapChangerImpl that = (RatioTapChangerImpl) o;
        if (!Objects.equals(that.getTransformer().getClass(), getTransformer().getClass())) {
            return false;
        }
        // check ratio tap changer are on same leg
        if (that.getTransformer() instanceof ThreeWindingsTransformerImpl &&
            !Objects.equals(((ThreeWindingsTransformerImpl.LegImpl) parent).getSide(),
                ((ThreeWindingsTransformerImpl.LegImpl) that.getParent()).getSide())) {
            return false;
        }
        return Objects.equals(getTransformer().getId(), that.getTransformer().getId()) &&
            Objects.equals(getRegulationMode(), that.getRegulationMode()) &&
            Objects.equals(getRegulationValue(), that.getRegulationValue());
    }

    @Override
    public int hashCode() {
        return Objects.hash(getParent(), getTransformer().getId(), getRegulationMode(), getRegulationValue());
    }

    @Deprecated(forRemoval = true, since = "7.4.0")
    @Override
    public RegulationMode getRegulationMode() {
        VoltageRegulation voltageRegulation = getVoltageRegulation();
        return voltageRegulation != null ? voltageRegulation.getMode() : null;
    }

    @Deprecated(forRemoval = true, since = "7.4.0")
    @Override
    public RatioTapChanger setRegulationMode(RegulationMode regulationMode) {
        RegulationMode oldValue = null;
        VoltageRegulation voltageRegulation = getVoltageRegulation();
        if (voltageRegulation != null) {
            oldValue = voltageRegulation.getMode();
            voltageRegulation.setMode(regulationMode);
        } else {
            newVoltageRegulation()
                .withMode(regulationMode)
                .withRegulating(false)
                .build();
        }
        index.notifyUpdate(getTransformer(), getTapChangerAttribute() + ".regulationMode", index.getNetwork().getVariantManager().getWorkingVariantId(), oldValue, regulationMode);
        return this;
    }

    @Deprecated(forRemoval = true, since = "7.4.0")
    @Override
    public double getRegulationValue() {
        VoltageRegulation voltageRegulation = getVoltageRegulation();
        return voltageRegulation != null ? voltageRegulation.getTargetValue() : Double.NaN;
    }

    @Deprecated(forRemoval = true, since = "7.4.0")
    @Override
    public RatioTapChanger setRegulationValue(double regulationValue) {
        double oldValue = Double.NaN;
        VoltageRegulation voltageRegulation = getVoltageRegulation();
        if (voltageRegulation != null) {
            oldValue = voltageRegulation.getTargetValue();
            voltageRegulation.setTargetValue(regulationValue);
        } else {
            newVoltageRegulation()
                .withMode(RegulationMode.VOLTAGE)
                .withRegulating(false)
                .withTargetValue(regulationValue)
                .build();
        }
        String variantId = index.getNetwork().getVariantManager().getWorkingVariantId();
        index.notifyUpdate(getTransformer(), getTapChangerAttribute() + ".regulationValue", variantId, oldValue, regulationValue);
        return this;
    }

    @Deprecated(forRemoval = true, since = "7.4.0")
    @Override
    public double getTargetV() {
        VoltageRegulation voltageRegulation = getVoltageRegulation();
        return voltageRegulation != null && isWithMode(RegulationMode.VOLTAGE) ? voltageRegulation.getTargetValue() : Double.NaN;
    }

    @Deprecated(forRemoval = true, since = "7.4.0")
    @Override
    public RatioTapChanger setTargetV(double targetV) {
        double oldValue = Double.NaN;
        VoltageRegulation.VoltageRegulationAttributes attributes = toVoltageRegulationAttributes(a -> a.withTargetValue(targetV).withMode(RegulationMode.VOLTAGE));
        ValidationUtil.checkRatioTapChangerRegulation(parent, attributes,
            hasLoadTapChangingCapabilities(),
            parent.getNetwork(), parent.getNetwork().getMinValidationLevel(), parent.getNetwork().getReportNodeContext().getReportNode());
        VoltageRegulation voltageRegulation = getVoltageRegulation();
        String variantId = index.getNetwork().getVariantManager().getWorkingVariantId();
        if (voltageRegulation != null) {
            if (!Double.isNaN(targetV) && !isWithMode(RegulationMode.VOLTAGE)) {
                RegulationMode oldMode = voltageRegulation.getMode();
                voltageRegulation.setMode(RegulationMode.VOLTAGE);
                index.notifyUpdate(getTransformer(), getTapChangerAttribute() + ".regulationMode", variantId, oldMode, RegulationMode.VOLTAGE);
            }
            if (isWithMode(RegulationMode.VOLTAGE)) {
                oldValue = voltageRegulation.getTargetValue();
                voltageRegulation.setTargetValue(targetV);
            }
        } else {
            newVoltageRegulation()
                .withMode(RegulationMode.VOLTAGE)
                .withTargetValue(targetV)
                .withRegulating(false)
                .build();
        }
        index.notifyUpdate(getTransformer(), getTapChangerAttribute() + ".regulationValue", variantId, oldValue, targetV);
        return this;
    }

    @Deprecated(forRemoval = true, since = "7.4.0")
    @Override
    public RatioTapChangerImpl setRegulating(boolean regulating) {
        NetworkImpl network = index.getNetwork();
        VoltageRegulation.VoltageRegulationAttributes attributes = toVoltageRegulationAttributes(a -> a.withRegulating(regulating));
        ValidationUtil.checkRatioTapChangerRegulation(parent, attributes,
            hasLoadTapChangingCapabilities(),
            network, network.getMinValidationLevel(), network.getReportNodeContext().getReportNode());
        Set<TapChanger<?, ?, ?, ?>> tapChangers = new HashSet<>(parent.getAllTapChangers());
        tapChangers.remove(parent.getRatioTapChanger());
        ValidationUtil.checkOnlyOneTapChangerRegulatingEnabled(parent, tapChangers, regulating,
            network.getMinValidationLevel(), network.getReportNodeContext().getReportNode());
        VoltageRegulation voltageRegulation = getVoltageRegulation();
        if (voltageRegulation != null) {
            boolean oldValue = voltageRegulation.isRegulating();
            voltageRegulation.setRegulating(regulating);
            String variantId = network.getVariantManager().getWorkingVariantId();
            index.notifyUpdate(getTransformer(), getTapChangerAttribute() + ".regulating", variantId, oldValue, regulating);
        } else if (regulating) {
            // This will throw an exception because the target value is not set
            // (called to have the same message as everywhere else)
            newVoltageRegulation()
                .withMode(RegulationMode.VOLTAGE)
                .withRegulating(true)
                .build();
        }
        return this;
    }

    @Deprecated(forRemoval = true, since = "7.4.0")
    @Override
    public RatioTapChangerImpl setRegulationTerminal(Terminal regulationTerminal) {
        NetworkImpl network = index.getNetwork();
        VoltageRegulation.VoltageRegulationAttributes attributes = toVoltageRegulationAttributes(a -> a.withTerminalAndTargetValue(regulationTerminal, getRegulationValue()));
        ValidationUtil.checkRatioTapChangerRegulation(parent, attributes,
            hasLoadTapChangingCapabilities(),
            network, network.getMinValidationLevel(), network.getReportNodeContext().getReportNode());
        Terminal oldValue = null;
        VoltageRegulation voltageRegulation = getVoltageRegulation();
        if (voltageRegulation != null) {
            oldValue = voltageRegulation.getTerminal();
            voltageRegulation.setTerminal(regulationTerminal, getRegulationValue());
        } else {
            newVoltageRegulation()
                .withMode(RegulationMode.VOLTAGE)
                .withRegulating(false)
                .withTerminal(regulationTerminal)
                .build();
        }
        String variantId = network.getVariantManager().getWorkingVariantId();
        index.notifyUpdate(getTransformer(), getTapChangerAttribute() + ".regulationTerminal", variantId, oldValue, regulationTerminal);
        return this;
    }

    @Deprecated(forRemoval = true, since = "7.4.0")
    @Override
    public Terminal getRegulationTerminal() {
        return this.getRegulatingTerminal();
    }

    @Deprecated(forRemoval = true, since = "7.4.0")
    @Override
    public double getTargetDeadband() {
        VoltageRegulation voltageRegulation = getVoltageRegulation();
        return voltageRegulation != null ? voltageRegulation.getTargetDeadband() : Double.NaN;
    }

    @Deprecated(forRemoval = true, since = "7.4.0")
    @Override
    public RatioTapChangerImpl setTargetDeadband(double targetDeadband) {
        double oldValue = Double.NaN;
        VoltageRegulation voltageRegulation = getVoltageRegulation();
        if (voltageRegulation != null) {
            oldValue = voltageRegulation.getTargetDeadband();
            voltageRegulation.setTargetDeadband(targetDeadband);
        } else {
            newVoltageRegulation()
                .withMode(RegulationMode.VOLTAGE)
                .withRegulating(false)
                .withTargetDeadband(targetDeadband)
                .build();
        }
        String variantId = index.getNetwork().getVariantManager().getWorkingVariantId();
        index.notifyUpdate(getTransformer(), getTapChangerAttribute() + ".targetDeadband", variantId, oldValue, targetDeadband);
        return this;
    }
}
