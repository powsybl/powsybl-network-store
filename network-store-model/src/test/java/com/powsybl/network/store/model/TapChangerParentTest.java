/**
 * Copyright (c) 2022, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.powsybl.network.store.model;

import com.powsybl.iidm.network.PhaseTapChanger.RegulationMode;
import com.powsybl.iidm.network.regulation.VoltageRegulationAdder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * @author Sylvain Bouzols <sylvain.bouzols at rte-france.com>
 */
class TapChangerParentTest {

    List<TapChangerStepAttributes> tapChangerStepsA;
    List<TapChangerStepAttributes> tapChangerStepsB;
    List<TapChangerStepAttributes> tapChangerStepsC;

    @BeforeEach
    void setUp() {
        tapChangerStepsA = new ArrayList<>();
        tapChangerStepsA.add(TapChangerStepAttributes.builder()
            .rho(1.)
            .r(2.)
            .g(3.)
            .b(4.)
            .x(5.)
            .alpha(6.)
            .build()
        );
        tapChangerStepsA.add(TapChangerStepAttributes.builder()
            .rho(1.1)
            .r(2.1)
            .g(3.1)
            .b(4.1)
            .x(5.1)
            .alpha(6.1)
            .build()
        );
        tapChangerStepsA.add(TapChangerStepAttributes.builder()
            .rho(1.2)
            .r(2.2)
            .g(3.2)
            .b(4.2)
            .x(5.2)
            .alpha(6.2)
            .build()
        );

        tapChangerStepsB = new ArrayList<>();
        tapChangerStepsB.add(TapChangerStepAttributes.builder()
            .rho(10.)
            .r(20.)
            .g(30.)
            .b(40.)
            .x(50.)
            .build()
        );
        tapChangerStepsB.add(TapChangerStepAttributes.builder()
            .rho(10.1)
            .r(20.1)
            .g(30.1)
            .b(40.1)
            .x(50.1)
            .build()
        );

        tapChangerStepsC = new ArrayList<>();
        tapChangerStepsC.add(TapChangerStepAttributes.builder()
            .rho(11.)
            .r(21.)
            .g(31.)
            .b(41.)
            .x(51.)
            .alpha(61.)
            .build()
        );
    }

    @Test
    void twoWindingsTransformertapChangerAttributesTest() {
        RegulatingPointAttributes phaseTapChangerRegulatingPointAttributes = RegulatingPointAttributes.builder()
            .regulatingEquipmentId("id2WT")
            .regulatingResourceType(ResourceType.TWO_WINDINGS_TRANSFORMER)
            .regulatingTapChangerType(RegulatingTapChangerType.PHASE_TAP_CHANGER)
            .regulationMode(RegulationMode.ACTIVE_POWER_CONTROL.toString())
            .regulatingTerminal(TerminalRefAttributes.builder()
                .connectableId("connectableId")
                .side("this side").build())
            .regulatedResourceType(ResourceType.LOAD)
            .regulating(true)
            .build();

        RegulatingPointAttributes ratioTapChangerRegulatingPointAttributes = RegulatingPointAttributes.builder()
            .regulatingEquipmentId("id2WT")
            .regulatingResourceType(ResourceType.TWO_WINDINGS_TRANSFORMER)
            .regulatingTapChangerType(RegulatingTapChangerType.RATIO_TAP_CHANGER)
            .regulatingTerminal(TerminalRefAttributes.builder()
                .connectableId("connectableId")
                .side("this side").build())
            .regulatedResourceType(ResourceType.LOAD)
            .regulating(true)
            .build();
        Resource<TwoWindingsTransformerAttributes> resourceTransformer = Resource.twoWindingsTransformerBuilder()
                .id("id2WT")
                .attributes(TwoWindingsTransformerAttributes.builder()
                        .voltageLevelId1("vl1")
                        .voltageLevelId2("vl2")
                        .name("id2WT")
                        .node1(1)
                        .node2(1)
                        .bus1("bus1")
                        .bus2("bus2")
                        .r(1)
                        .x(1)
                        .b(1)
                        .g(1)
                        .ratedU1(1.)
                        .ratedU2(1.)
                        .phaseTapChangerAttributes(PhaseTapChangerAttributes.builder()
                                .lowTapPosition(1)
                                .regulatingPoint(ratioTapChangerRegulatingPointAttributes)
                                .regulationValue(10.)
                                .steps(tapChangerStepsA)
                                .build()
                        )
                        .ratioTapChangerAttributes(RatioTapChangerAttributes.builder()
                                .lowTapPosition(1)
                                .regulatingPoint(phaseTapChangerRegulatingPointAttributes)
                                .loadTapChangingCapabilities(true)
                                .targetDeadband(1.)
                                .voltageRegulation(VoltageRegulationAttributes.builder().targetValue(10.).build())
                                .steps(tapChangerStepsB)
                                .build()
                        )
                        .build())
                .build();

        TwoWindingsTransformerAttributes twoWTAttributes = resourceTransformer.getAttributes();

        assertEquals(3, twoWTAttributes.getPhaseTapChangerAttributes().getSteps().size());
        assertEquals(2, twoWTAttributes.getRatioTapChangerAttributes().getSteps().size());

        twoWTAttributes.getPhaseTapChangerAttributes().getSteps().add(TapChangerStepAttributes.builder()
            .rho(1.3)
            .r(2.3)
            .g(3.3)
            .b(4.3)
            .x(5.3)
            .alpha(6.3)
            .build()
        );
        twoWTAttributes.getRatioTapChangerAttributes().getSteps().add(TapChangerStepAttributes.builder()
            .rho(10.2)
            .r(20.2)
            .g(30.2)
            .b(40.2)
            .x(50.2)
            .build()
        );

        assertEquals(4, twoWTAttributes.getPhaseTapChangerAttributes().getSteps().size());
        assertEquals(3, twoWTAttributes.getRatioTapChangerAttributes().getSteps().size());

    }

    @Test
    void threeWindingsTransformertapChangerAttributesTest() {
        RegulatingPointAttributes phaseTapChangerRegulatingPointAttributes = RegulatingPointAttributes.builder()
            .regulatingEquipmentId("id2WT")
            .regulatingResourceType(ResourceType.TWO_WINDINGS_TRANSFORMER)
            .regulatingTapChangerType(RegulatingTapChangerType.PHASE_TAP_CHANGER)
            .regulationMode(RegulationMode.ACTIVE_POWER_CONTROL.toString())
            .regulatingTerminal(TerminalRefAttributes.builder()
                .connectableId("connectableId")
                .side("this side").build())
            .regulatedResourceType(ResourceType.LOAD)
            .regulating(true)
            .build();

        RegulatingPointAttributes phaseTapChangerRegulatingPointAttributes2 = RegulatingPointAttributes.builder()
            .regulatingEquipmentId("id2WT")
            .regulatingResourceType(ResourceType.TWO_WINDINGS_TRANSFORMER)
            .regulatingTapChangerType(RegulatingTapChangerType.PHASE_TAP_CHANGER)
            .regulationMode(RegulationMode.CURRENT_LIMITER.toString())
            .regulatingTerminal(TerminalRefAttributes.builder()
                .connectableId("connectableId")
                .side("this side").build())
            .regulatedResourceType(ResourceType.LOAD)
            .regulating(true)
            .build();

        RegulatingPointAttributes ratioTapChangerRegulatingPointAttributes = RegulatingPointAttributes.builder()
            .regulatingEquipmentId("id2WT")
            .regulatingResourceType(ResourceType.TWO_WINDINGS_TRANSFORMER)
            .regulatingTapChangerType(RegulatingTapChangerType.RATIO_TAP_CHANGER)
            .regulatingTerminal(TerminalRefAttributes.builder()
                .connectableId("connectableId")
                .side("this side").build())
            .regulatedResourceType(ResourceType.LOAD)
            .regulating(true)
            .build();

        Resource<ThreeWindingsTransformerAttributes> resourceTransformer = Resource.threeWindingsTransformerBuilder()
                .id("id3WT")
                .attributes(ThreeWindingsTransformerAttributes.builder()
                        .name("id3WT")
                        .ratedU0(1)
                        .leg1(LegAttributes.builder()
                            .phaseTapChangerAttributes(PhaseTapChangerAttributes.builder()
                                .lowTapPosition(1)
                                .regulatingPoint(phaseTapChangerRegulatingPointAttributes)
                                .regulationValue(10.)
                                .steps(tapChangerStepsA)
                                .build()
                            )
                            .build()
                        )
                        .leg2(LegAttributes.builder()
                            .ratioTapChangerAttributes(RatioTapChangerAttributes.builder()
                                .lowTapPosition(1)
                                .regulatingPoint(ratioTapChangerRegulatingPointAttributes)
                                .loadTapChangingCapabilities(true)
                                .targetDeadband(1.)
                                .voltageRegulation(VoltageRegulationAttributes.builder().targetValue(10.).build())
                                .steps(tapChangerStepsB)
                                .build()
                            )
                            .build()
                        )
                        .leg3(LegAttributes.builder()
                            .phaseTapChangerAttributes(PhaseTapChangerAttributes.builder()
                                .lowTapPosition(1)
                                .regulatingPoint(phaseTapChangerRegulatingPointAttributes2)
                                .regulationValue(20.)
                                .steps(tapChangerStepsC)
                                .build()
                            )
                            .build()
                        )
                        .build())
                .build();

        ThreeWindingsTransformerAttributes threeWTAttributes = resourceTransformer.getAttributes();

        assertEquals(3, threeWTAttributes.getLeg(1).getPhaseTapChangerAttributes().getSteps().size());
        assertNull(threeWTAttributes.getLeg(2).getPhaseTapChangerAttributes());
        assertEquals(1, threeWTAttributes.getLeg(3).getPhaseTapChangerAttributes().getSteps().size());
        assertEquals(2, threeWTAttributes.getLeg(2).getRatioTapChangerAttributes().getSteps().size());
        assertNull(threeWTAttributes.getLeg(1).getRatioTapChangerAttributes());
        assertNull(threeWTAttributes.getLeg(3).getRatioTapChangerAttributes());

    }
}
