/**
 * Copyright (c) 2023, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.powsybl.network.store.iidm.impl;

import com.powsybl.cgmes.conformity.CgmesConformity1Catalog;
import com.powsybl.cgmes.conversion.CgmesImport;
import com.powsybl.cgmes.extensions.CgmesTapChangers;
import com.powsybl.iidm.network.*;
import com.powsybl.iidm.network.events.RemovalNetworkEvent;
import com.powsybl.iidm.network.events.UpdateNetworkEvent;
import com.powsybl.iidm.network.extensions.ConnectablePosition;
import com.powsybl.iidm.network.extensions.ConnectablePositionAdder;
import com.powsybl.iidm.network.extensions.TwoWindingsTransformerPhaseAngleClock;
import com.powsybl.iidm.network.extensions.TwoWindingsTransformerPhaseAngleClockAdder;
import com.powsybl.iidm.network.regulation.RegulationMode;
import com.powsybl.iidm.network.regulation.VoltageRegulation;
import com.powsybl.iidm.network.test.FourSubstationsNodeBreakerFactory;
import com.powsybl.network.store.iidm.impl.extensions.CgmesTapChangersImpl;
import com.powsybl.network.store.model.ResourceType;
import com.powsybl.network.store.model.TerminalRefAttributes;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

/**
 * @author Ayoub LABIDI <ayoub.labidi at rte-france.com>
 */
class TwoWindingsTransformerTest {

    @Test
    void testTapChangerRemoval() {
        Network network = createNetwork();

        //test remove RatioTapChanger
        TwoWindingsTransformer twtWithRatioTapChanger = network.getTwoWindingsTransformer("b94318f6-6d24-4f56-96b9-df2531ad6543");
        twtWithRatioTapChanger.getRatioTapChanger().remove();
        assertNull(twtWithRatioTapChanger.getRatioTapChanger());

        //test remove PhaseTapChanger
        TwoWindingsTransformer twtWithPhaseTapChanger = network.getTwoWindingsTransformer("a708c3bc-465d-4fe7-b6ef-6fa6408a62b0");
        twtWithPhaseTapChanger.getPhaseTapChanger().remove();
        assertNull(twtWithPhaseTapChanger.getPhaseTapChanger());
    }

    @Test
    void testRemoveRatioTapChangerRegulationClearsRemoteTerminal() {
        Network network = FourSubstationsNodeBreakerFactory.create();
        RatioTapChanger ratioTapChanger = network.getTwoWindingsTransformer("TWT").getRatioTapChanger();
        Load load = network.getLoad("LD1");
        Terminal terminal = load.getTerminal();
        ratioTapChanger.getVoltageRegulation().setTerminal(terminal, 225);

        assertEquals(1, ((LoadImpl) load).getResource().getAttributes().getRegulatingEquipments().size());
        ratioTapChanger.removeVoltageRegulation();
        assertTrue(((LoadImpl) load).getResource().getAttributes().getRegulatingEquipments().isEmpty());
        assertTrue(terminal.getReferrers().isEmpty());

        ratioTapChanger.newVoltageRegulation()
            .withMode(RegulationMode.VOLTAGE)
            .withTerminal(terminal)
            .withTargetValue(225)
            .withRegulating(false)
            .build();
        assertEquals(1, ((LoadImpl) load).getResource().getAttributes().getRegulatingEquipments().size());

        ratioTapChanger.remove();
        assertTrue(((LoadImpl) load).getResource().getAttributes().getRegulatingEquipments().isEmpty());
        assertTrue(terminal.getReferrers().isEmpty());
    }

    @Test
    void testTapChangerEqualsAndHashCode() {
        Network network = createNetwork();
        TwoWindingsTransformer twtWithPhaseTapChanger = network.getTwoWindingsTransformer("a708c3bc-465d-4fe7-b6ef-6fa6408a62b0");
        TwoWindingsTransformer twtWithRatioTapChanger = network.getTwoWindingsTransformer("b94318f6-6d24-4f56-96b9-df2531ad6543");
        Set<PhaseTapChanger> phaseTapChangers = new HashSet<>();
        phaseTapChangers.add(twtWithPhaseTapChanger.getPhaseTapChanger());

        // use the equals and the hashcode of PhaseTapChangerImpl
        phaseTapChangers.remove(twtWithPhaseTapChanger.getPhaseTapChanger());

        assertEquals(0, phaseTapChangers.size());
        PhaseTapChanger phaseTapChanger = twtWithPhaseTapChanger.getPhaseTapChanger();
        RatioTapChanger ratioTapChanger = twtWithRatioTapChanger.getRatioTapChanger();
        assertEquals(phaseTapChanger, phaseTapChanger);
        assertEquals(ratioTapChanger, ratioTapChanger);
        assertNotNull(phaseTapChanger);
        assertNotNull(ratioTapChanger);
        assertNotEquals(phaseTapChanger, ratioTapChanger);
        assertNotEquals(ratioTapChanger, phaseTapChanger);
    }

    @Test
    void testTapChangerStepsReplacement() {
        Network network = createNetwork();

        // Test ratio tap changer steps replacement
        RatioTapChanger ratioTapChanger = network.getTwoWindingsTransformer("b94318f6-6d24-4f56-96b9-df2531ad6543").getRatioTapChanger();
        assertEquals(25, ratioTapChanger.getStepCount());
        RatioTapChangerStepsReplacer ratioStepsReplacer = ratioTapChanger.stepsReplacer()
            .beginStep()
            .setR(1.0)
            .setX(2.0)
            .setG(3.0)
            .setB(4.0)
            .setRho(5.0)
            .endStep()
            .beginStep()
            .setR(6.0)
            .setX(7.0)
            .setG(8.0)
            .setB(9.0)
            .setRho(10.0)
            .endStep();
        assertEquals("2 windings transformer 'b94318f6-6d24-4f56-96b9-df2531ad6543': incorrect tap position 10 [1, 2]",
            assertThrows(ValidationException.class, ratioStepsReplacer::replaceSteps).getMessage());
        ratioTapChanger.setTapPosition(1);
        ratioTapChanger.setSolvedTapPosition(1);
        ratioStepsReplacer.replaceSteps();
        assertEquals(2, ratioTapChanger.getStepCount());
        int ratioLowTapPosition = ratioTapChanger.getLowTapPosition();
        assertEquals(1.0, ratioTapChanger.getStep(ratioLowTapPosition).getR());
        assertEquals(2.0, ratioTapChanger.getStep(ratioLowTapPosition).getX());
        assertEquals(3.0, ratioTapChanger.getStep(ratioLowTapPosition).getG());
        assertEquals(4.0, ratioTapChanger.getStep(ratioLowTapPosition).getB());
        assertEquals(5.0, ratioTapChanger.getStep(ratioLowTapPosition).getRho());
        assertEquals(6.0, ratioTapChanger.getStep(ratioLowTapPosition + 1).getR());
        assertEquals(7.0, ratioTapChanger.getStep(ratioLowTapPosition + 1).getX());
        assertEquals(8.0, ratioTapChanger.getStep(ratioLowTapPosition + 1).getG());
        assertEquals(9.0, ratioTapChanger.getStep(ratioLowTapPosition + 1).getB());
        assertEquals(10.0, ratioTapChanger.getStep(ratioLowTapPosition + 1).getRho());

        // Test phase tap changer steps replacement
        PhaseTapChanger phaseTapChanger = network.getTwoWindingsTransformer("a708c3bc-465d-4fe7-b6ef-6fa6408a62b0").getPhaseTapChanger();
        assertEquals(25, phaseTapChanger.getStepCount());
        PhaseTapChangerStepsReplacer phaseStepsReplacer = phaseTapChanger.stepsReplacer()
            .beginStep()
            .setR(6.0)
            .setX(5.0)
            .setG(4.0)
            .setB(3.0)
            .setAlpha(2.0)
            .setRho(1.0)
            .endStep();
        assertEquals("2 windings transformer 'a708c3bc-465d-4fe7-b6ef-6fa6408a62b0': incorrect tap position 10 [1, 1]",
            assertThrows(ValidationException.class, phaseStepsReplacer::replaceSteps).getMessage());
        phaseTapChanger.setTapPosition(1);
        phaseTapChanger.setSolvedTapPosition(1);
        phaseStepsReplacer.replaceSteps();
        assertEquals(1, phaseTapChanger.getStepCount());
        int phaseLowTapPosition = phaseTapChanger.getLowTapPosition();
        assertEquals(6.0, phaseTapChanger.getStep(phaseLowTapPosition).getR());
        assertEquals(5.0, phaseTapChanger.getStep(phaseLowTapPosition).getX());
        assertEquals(4.0, phaseTapChanger.getStep(phaseLowTapPosition).getG());
        assertEquals(3.0, phaseTapChanger.getStep(phaseLowTapPosition).getB());
        assertEquals(2.0, phaseTapChanger.getStep(phaseLowTapPosition).getAlpha());
        assertEquals(1.0, phaseTapChanger.getStep(phaseLowTapPosition).getRho());

        phaseTapChanger.getStep(phaseLowTapPosition).setRho(1.5);
        phaseTapChanger.getStep(phaseLowTapPosition).setR(6.5);
        phaseTapChanger.getStep(phaseLowTapPosition).setX(5.5);
        phaseTapChanger.getStep(phaseLowTapPosition).setB(3.5);
        phaseTapChanger.getStep(phaseLowTapPosition).setG(4.5);
        phaseTapChanger.getStep(phaseLowTapPosition).setAlpha(2.5);
        assertEquals(6.5, phaseTapChanger.getStep(phaseLowTapPosition).getR());
        assertEquals(5.5, phaseTapChanger.getStep(phaseLowTapPosition).getX());
        assertEquals(4.5, phaseTapChanger.getStep(phaseLowTapPosition).getG());
        assertEquals(3.5, phaseTapChanger.getStep(phaseLowTapPosition).getB());
        assertEquals(2.5, phaseTapChanger.getStep(phaseLowTapPosition).getAlpha());
        assertEquals(1.5, phaseTapChanger.getStep(phaseLowTapPosition).getRho());
    }

    @Test
    void testTapChangerNeutralPosition() {
        Network network = createNetwork();

        // Test ratio tap changer neutral position
        RatioTapChanger ratioTapChanger = network.getTwoWindingsTransformer("b94318f6-6d24-4f56-96b9-df2531ad6543").getRatioTapChanger();
        assertEquals(25, ratioTapChanger.getStepCount());
        assertEquals(13, ratioTapChanger.getNeutralPosition().orElseThrow());
        assertEquals(ratioTapChanger.getNeutralStep().orElseThrow().getR(), ratioTapChanger.getStep(13).getR());
        assertEquals(ratioTapChanger.getNeutralStep().orElseThrow().getB(), ratioTapChanger.getStep(13).getB());
        assertEquals(ratioTapChanger.getNeutralStep().orElseThrow().getG(), ratioTapChanger.getStep(13).getG());
        assertEquals(ratioTapChanger.getNeutralStep().orElseThrow().getX(), ratioTapChanger.getStep(13).getX());
        assertEquals(ratioTapChanger.getNeutralStep().orElseThrow().getRho(), ratioTapChanger.getStep(13).getRho());

        // Test phase tap changer neutral position
        PhaseTapChanger phaseTapChanger = network.getTwoWindingsTransformer("a708c3bc-465d-4fe7-b6ef-6fa6408a62b0").getPhaseTapChanger();
        assertEquals(25, phaseTapChanger.getStepCount());
        assertEquals(13, phaseTapChanger.getNeutralPosition().orElseThrow());
        assertEquals(phaseTapChanger.getNeutralStep().orElseThrow().getR(), phaseTapChanger.getStep(13).getR());
        assertEquals(phaseTapChanger.getNeutralStep().orElseThrow().getB(), phaseTapChanger.getStep(13).getB());
        assertEquals(phaseTapChanger.getNeutralStep().orElseThrow().getG(), phaseTapChanger.getStep(13).getG());
        assertEquals(phaseTapChanger.getNeutralStep().orElseThrow().getX(), phaseTapChanger.getStep(13).getX());
        assertEquals(phaseTapChanger.getNeutralStep().orElseThrow().getRho(), phaseTapChanger.getStep(13).getRho());
        assertEquals(phaseTapChanger.getNeutralStep().orElseThrow().getAlpha(), phaseTapChanger.getStep(13).getAlpha());

        // Test with no phase tap changer neutral position
        PhaseTapChanger phaseTapChanger2 = network.getTwoWindingsTransformer("e482b89a-fa84-4ea9-8e70-a83d44790957")
                .newPhaseTapChanger()
                .beginStep()
                .setR(1)
                .setAlpha(12)
                .setRho(13)
                .endStep()
                .setTapPosition(0)
                .add();
        assertTrue(phaseTapChanger2.getNeutralPosition().isEmpty());
        assertTrue(phaseTapChanger2.getNeutralStep().isEmpty());

        // Test with no ratio tap changer neutral position
        RatioTapChanger ratioTapChanger2 = network.getTwoWindingsTransformer("e482b89a-fa84-4ea9-8e70-a83d44790957")
                .newRatioTapChanger()
                .beginStep()
                .setR(1)
                .setRho(13)
                .endStep()
                .setTapPosition(0)
                .add();
        assertTrue(ratioTapChanger2.getNeutralPosition().isEmpty());
        assertTrue(ratioTapChanger2.getNeutralStep().isEmpty());

        // Test with RatioTapChanger stepReplacer
        ratioTapChanger2.stepsReplacer()
                .beginStep()
                .setR(1.0)
                .setX(2.0)
                .setG(3.0)
                .setB(4.0)
                .setRho(6.0)
                .endStep()
                .beginStep()
                .setR(5.0)
                .setX(6.0)
                .setG(7.0)
                .setB(8.0)
                .setRho(7.0)
                .endStep()
                .beginStep()
                .setR(9.0)
                .setX(10.0)
                .setG(11.0)
                .setB(12.0)
                .setRho(1.0)
                .endStep()
                .replaceSteps();

        assertEquals(3, ratioTapChanger2.getStepCount());
        assertEquals(3, ratioTapChanger2.getAllSteps().size());
        assertEquals(0, ratioTapChanger2.getLowTapPosition());
        assertEquals(2, ratioTapChanger2.getHighTapPosition());
        assertEquals(2, ratioTapChanger2.getNeutralPosition().orElseThrow());

        //check neutral step attributes
        var ratioTapChangerNeutralStep = ratioTapChanger2.getNeutralStep().orElseThrow();
        assertEquals(1, ratioTapChangerNeutralStep.getRho());
        assertEquals(9, ratioTapChangerNeutralStep.getR());
        assertEquals(10, ratioTapChangerNeutralStep.getX());
        assertEquals(11, ratioTapChangerNeutralStep.getG());
        assertEquals(12, ratioTapChangerNeutralStep.getB());

        //test with PhaseTapChanger stepsReplacer
        phaseTapChanger2.stepsReplacer()
                .beginStep()
                .setR(1.0)
                .setX(2.0)
                .setG(3.0)
                .setB(4.0)
                .setAlpha(5.0)
                .setRho(6.0)
                .endStep()
                .beginStep()
                .setR(5.0)
                .setX(6.0)
                .setG(7.0)
                .setB(8.0)
                .setAlpha(6.0)
                .setRho(7.0)
                .endStep()
                .beginStep()
                .setR(9.0)
                .setX(10.0)
                .setG(11.0)
                .setB(12.0)
                .setAlpha(0.0)
                .setRho(1.0)
                .endStep()
                .replaceSteps();

        assertEquals(3, phaseTapChanger2.getStepCount());
        assertEquals(3, phaseTapChanger2.getAllSteps().size());
        assertEquals(0, phaseTapChanger2.getLowTapPosition());
        assertEquals(2, phaseTapChanger2.getHighTapPosition());
        assertEquals(2, phaseTapChanger2.getNeutralPosition().orElseThrow());

        //check neutral step attributes
        var phaseTapChangerNeutralStep = phaseTapChanger2.getNeutralStep().orElseThrow();
        assertEquals(0, phaseTapChangerNeutralStep.getAlpha());
        assertEquals(1, phaseTapChangerNeutralStep.getRho());
        assertEquals(9, phaseTapChangerNeutralStep.getR());
        assertEquals(10, phaseTapChangerNeutralStep.getX());
        assertEquals(11, phaseTapChangerNeutralStep.getG());
        assertEquals(12, phaseTapChangerNeutralStep.getB());
    }

    private Network createNetwork() {
        Properties properties = new Properties();
        properties.put(CgmesImport.IMPORT_CGM_WITH_SUBNETWORKS, "false");
        return Importer.find("CGMES")
            .importData(CgmesConformity1Catalog.microGridBaseCaseAssembled().dataSource(), new NetworkFactoryImpl(), properties);
    }

    @Test
    void testTerminals() {
        Network network = createNetwork();
        TwoWindingsTransformer twt = network.getTwoWindingsTransformer("e482b89a-fa84-4ea9-8e70-a83d44790957");
        assertNotNull(twt);
        assertInstanceOf(TwoWindingsTransformerImpl.class, twt);

        Terminal terminal1 = twt.getTerminal1();
        Terminal terminal2 = twt.getTerminal2();
        assertEquals(List.of(terminal1, terminal2), ((TwoWindingsTransformerImpl) twt).getTerminals(null));
        assertEquals(List.of(terminal1), ((TwoWindingsTransformerImpl) twt).getTerminals(ThreeSides.ONE));
        assertEquals(List.of(terminal2), ((TwoWindingsTransformerImpl) twt).getTerminals(ThreeSides.TWO));
        assertEquals(Collections.emptyList(), ((TwoWindingsTransformerImpl) twt).getTerminals(ThreeSides.THREE));
    }

    @Test
    void testRatioTapChangerRegulation() {
        String loadId = "69add5b4-70bd-4360-8a93-286256c0d38b";
        String twtId1 = "b94318f6-6d24-4f56-96b9-df2531ad6543";
        Network network = createNetwork();
        RatioTapChanger ratioTapChanger = network.getTwoWindingsTransformer(twtId1).getRatioTapChanger();
        assertEquals(twtId1, ratioTapChanger.getVoltageRegulation().getTerminal().getConnectable().getId());
        Load load = network.getLoad(loadId);
        ratioTapChanger.getVoltageRegulation().setTerminal(load.getTerminal(), ratioTapChanger.getVoltageRegulation().getTargetValue());
        assertEquals(loadId, ratioTapChanger.getVoltageRegulation().getTerminal().getConnectable().getId());
        load.remove();

        assertEquals(RegulationMode.VOLTAGE, ratioTapChanger.getVoltageRegulation().getMode());
        assertNull(ratioTapChanger.getVoltageRegulation().getTerminal());
        assertFalse(ratioTapChanger.isRegulating());
    }

    @Test
    void testPhaseTapChangerRegulation() {
        String loadId = "69add5b4-70bd-4360-8a93-286256c0d38b";
        String twtId2 = "a708c3bc-465d-4fe7-b6ef-6fa6408a62b0";
        Network network = createNetwork();
        Load load = network.getLoad(loadId);

        PhaseTapChanger phaseTapChanger = network.getTwoWindingsTransformer(twtId2).getPhaseTapChanger();
        phaseTapChanger.setRegulationTerminal(load.getTerminal());
        assertEquals(loadId, phaseTapChanger.getRegulationTerminal().getConnectable().getId());
        phaseTapChanger.setRegulationMode(PhaseTapChanger.RegulationMode.ACTIVE_POWER_CONTROL);
        phaseTapChanger.setLoadTapChangingCapabilities(true);
        phaseTapChanger.setRegulating(true);
        load.remove();

        assertEquals(PhaseTapChanger.RegulationMode.ACTIVE_POWER_CONTROL, phaseTapChanger.getRegulationMode());
        assertFalse(phaseTapChanger.isRegulating());
        assertNull(phaseTapChanger.getRegulationTerminal());
    }

    @Test
    void settersTest() {
        Network network = createNetwork();
        TwoWindingsTransformer twt = network.getTwoWindingsTransformer("e482b89a-fa84-4ea9-8e70-a83d44790957");

        twt.setR(4.);
        twt.setX(8.);
        twt.setG(2.);
        twt.setB(7.);
        twt.setRatedU1(12.);
        twt.setRatedU2(14.);
        twt.setRatedS(16.);

        assertEquals(4., twt.getR());
        assertEquals(8., twt.getX());
        assertEquals(2., twt.getG());
        assertEquals(7., twt.getB());
        assertEquals(12., twt.getRatedU1());
        assertEquals(14., twt.getRatedU2());
        assertEquals(16., twt.getRatedS());
    }

    @Test
    void createWithVoltageRegulationTest() {
        Network network = createNetwork();
        network.getSubstation("37e14a0f-5e34-4647-a062-8bfd9305fa9d")
            .newTwoWindingsTransformer()
            .setId("test")
            .setVoltageLevel1("b10b171b-3bc5-4849-bb1f-61ed9ea1ec7c")
            .setConnectableBus1("99b219f3-4593-428b-a4da-124a54630178")
            .setVoltageLevel2("469df5f7-058f-4451-a998-57a48e8a56fe")
            .setConnectableBus2("e44141af-f1dc-44d3-bfa4-b674e5c953d7")
            .setR(250)
            .setX(100)
            .setG(52)
            .setB(12)
            .setRatedU1(225)
            .setRatedU2(380)
            .add();
        TwoWindingsTransformer twt = network.getTwoWindingsTransformer("test");
        twt.newRatioTapChanger()
            .setLowTapPosition(0)
            .setTapPosition(0)
            .newVoltageRegulation()
            .withMode(RegulationMode.VOLTAGE)
            .withRegulating(false)
            .withTerminal(network.getLoad("69add5b4-70bd-4360-8a93-286256c0d38b").getTerminal())
            .withTargetDeadband(22)
            .withTargetValue(220)
            .add()
            .beginStep()
            .setRho(0.99)
            .setR(1.)
            .setX(4.)
            .setG(0.5)
            .setB(1.5)
            .endStep()
            .beginStep()
            .setRho(1)
            .setR(1.1)
            .setX(4.1)
            .setG(0.6)
            .setB(1.6)
            .endStep()
            .beginStep()
            .setRho(1.01)
            .setR(1.2)
            .setX(4.2)
            .setG(0.7)
            .setB(1.7)
            .endStep()
            .add();
        assertEquals(network.getLoad("69add5b4-70bd-4360-8a93-286256c0d38b").getTerminal(),
                twt.getRatioTapChanger().getVoltageRegulation().getTerminal());
    }

    @Test
    void testTwoWindingsTransformerRemovalEvents() {
        Network network = createNetwork();
        String twoWindingsTransformerId = "b94318f6-6d24-4f56-96b9-df2531ad6543";
        TwoWindingsTransformer twoWindingsTransformer = network.getTwoWindingsTransformer(twoWindingsTransformerId);
        assertNotNull(twoWindingsTransformer);
        String generatorId = "550ebe0d-f2b2-48c1-991f-cebea43a21aa";
        Generator generator = network.getGenerator(generatorId);
        assertNotNull(generator);

        // Add regulation to the generator
        generator.newVoltageRegulation()
                .withMode(RegulationMode.VOLTAGE)
                .withRegulating(false)
                .withTargetValue(generator.getRegulatingTargetV())
                .withTerminal(twoWindingsTransformer.getTerminal(TwoSides.ONE))
                .build();

        // Add event listener on 2WT removal
        NetworkEventRecorder eventRecorder = new NetworkEventRecorder();
        network.addListener(eventRecorder);
        twoWindingsTransformer.remove();
        assertNull(network.getTwoWindingsTransformer(twoWindingsTransformerId));
        List<? extends Record> expectedEvents = List.of(
                new RemovalNetworkEvent(twoWindingsTransformerId, false),
                new UpdateNetworkEvent(twoWindingsTransformerId, "ratioTapChanger.VoltageRegulation.Terminal", VariantManagerConstants.INITIAL_VARIANT_ID,
                        TerminalRefAttributes.builder().connectableId(twoWindingsTransformerId).side(TwoSides.TWO.name()).build(), null),
                new UpdateNetworkEvent(generatorId, "VoltageRegulation.Terminal", VariantManagerConstants.INITIAL_VARIANT_ID,
                        TerminalRefAttributes.builder().connectableId(twoWindingsTransformerId).side(TwoSides.ONE.name()).build(), null),
                new UpdateNetworkEvent(generatorId, "regulatedResourceType", VariantManagerConstants.INITIAL_VARIANT_ID, ResourceType.TWO_WINDINGS_TRANSFORMER, ResourceType.GENERATOR),
                new RemovalNetworkEvent(twoWindingsTransformerId, true));
        // Order is not guaranteed with regulation events as we use Set for regulating equipments
        assertTrue(eventRecorder.getEvents().containsAll(expectedEvents));
        assertEquals(expectedEvents.size(), eventRecorder.getEvents().size());
    }

    @Test
    void testVoltageRegulationNotificationAttributeNames() {
        Network network = FourSubstationsNodeBreakerFactory.create();
        NetworkEventRecorder eventRecorder = new NetworkEventRecorder();
        network.addListener(eventRecorder);

        Generator generator = network.getGenerator("GH1");
        VoltageRegulation generatorVoltageRegulation = generator.getVoltageRegulation();
        generatorVoltageRegulation.setRegulating(!generatorVoltageRegulation.isRegulating());
        TwoWindingsTransformer twt = network.getTwoWindingsTransformer("TWT");
        VoltageRegulation rtcVoltageRegulation = twt.getRatioTapChanger().getVoltageRegulation();
        rtcVoltageRegulation.setTargetValue(rtcVoltageRegulation.getTargetValue() + 1);

        List<UpdateNetworkEvent> updateEvents = eventRecorder.getEvents().stream()
                .filter(UpdateNetworkEvent.class::isInstance)
                .map(UpdateNetworkEvent.class::cast)
                .toList();
        assertEquals(2, updateEvents.size());
        assertEquals(generator.getId(), updateEvents.get(0).id());
        assertEquals("VoltageRegulation.isRegulating", updateEvents.get(0).attribute());
        assertEquals(twt.getId(), updateEvents.get(1).id());
        assertEquals("ratioTapChanger.VoltageRegulation.TargetValue", updateEvents.get(1).attribute());
    }

    @Test
    void testPhaseTapChangerPositionsChecks() {
        Network network = createNetwork();
        TwoWindingsTransformer twtWithPhaseTapChanger = network.getTwoWindingsTransformer("a708c3bc-465d-4fe7-b6ef-6fa6408a62b0");
        assertNotNull(twtWithPhaseTapChanger.getPhaseTapChanger());
        PhaseTapChanger phaseTapChanger = twtWithPhaseTapChanger.getPhaseTapChanger();
        assertEquals(25, phaseTapChanger.getStepCount());
        String message = assertThrows(ValidationException.class, () -> phaseTapChanger.getStep(26)).getMessage();
        assertEquals("2 windings transformer 'a708c3bc-465d-4fe7-b6ef-6fa6408a62b0': incorrect tap position 26 [1, 25]", message);
        message = assertThrows(ValidationException.class, () -> phaseTapChanger.getStep(-1)).getMessage();
        assertEquals("2 windings transformer 'a708c3bc-465d-4fe7-b6ef-6fa6408a62b0': incorrect tap position -1 [1, 25]", message);

        assertEquals(10, phaseTapChanger.getTapPosition());
        phaseTapChanger.setLowTapPosition(2);
        assertEquals(2, phaseTapChanger.getLowTapPosition());
        assertEquals(11, phaseTapChanger.getTapPosition());
    }

    @Test
    void testRatioTapChangerPositionsChecks() {
        Network network = createNetwork();

        RatioTapChanger ratioTapChanger = network.getTwoWindingsTransformer("b94318f6-6d24-4f56-96b9-df2531ad6543").getRatioTapChanger();
        assertEquals(25, ratioTapChanger.getStepCount());
        String message = assertThrows(ValidationException.class, () -> ratioTapChanger.getStep(26)).getMessage();
        assertEquals("2 windings transformer 'b94318f6-6d24-4f56-96b9-df2531ad6543': incorrect tap position 26 [1, 25]", message);
        message = assertThrows(ValidationException.class, () -> ratioTapChanger.getStep(-1)).getMessage();
        assertEquals("2 windings transformer 'b94318f6-6d24-4f56-96b9-df2531ad6543': incorrect tap position -1 [1, 25]", message);

        assertEquals(10, ratioTapChanger.getTapPosition());
        ratioTapChanger.setLowTapPosition(2);
        assertEquals(2, ratioTapChanger.getLowTapPosition());
        assertEquals(11, ratioTapChanger.getTapPosition());
    }

    @Test
    void updateWithInvalidRegulationMode() {
        Network network = FourSubstationsNodeBreakerFactory.create();
        TwoWindingsTransformer twt = network.getTwoWindingsTransformer("TWT");
        PhaseTapChanger ptc = twt.getPhaseTapChanger();
        assertEquals("2 windings transformer 'TWT': phase regulation mode is not set",
                assertThrows(ValidationException.class, () -> ptc.setRegulationMode(null)).getMessage());
        network.setMinimumAcceptableValidationLevel(ValidationLevel.EQUIPMENT);
        ptc.setRegulationMode(null);
    }

    @Test
    void updateWithInvalidTargetDeadband() {
        Network network = FourSubstationsNodeBreakerFactory.create();
        TwoWindingsTransformer twt = network.getTwoWindingsTransformer("TWT");
        RatioTapChanger rtc = twt.getRatioTapChanger();
        VoltageRegulation voltageRegulation = rtc.getVoltageRegulation();
        assertEquals("2 windings transformer 'TWT': Undefined value for target deadband of regulating ratio tap changer",
                assertThrows(ValidationException.class, () -> voltageRegulation.setTargetDeadband(Double.NaN)).getMessage());
        network.setMinimumAcceptableValidationLevel(ValidationLevel.EQUIPMENT);
        voltageRegulation.setTargetDeadband(Double.NaN);
    }

    //TODO: to remove when deprecated voltage regulation methods are removed.
    @Test
    void testRatioTapChangerLegacyRegulationAccessors() {
        Network network = FourSubstationsNodeBreakerFactory.create();
        TwoWindingsTransformer twt = network.getTwoWindingsTransformer("TWT");
        RatioTapChanger ratioTapChanger = twt.getRatioTapChanger();

        assertEquals(225.0, ratioTapChanger.getRegulationValue());
        ratioTapChanger.setRegulationValue(230.0);
        assertEquals(230.0, ratioTapChanger.getRegulationValue());

        assertSame(ratioTapChanger, ratioTapChanger.setLocalTargetV(400.0));

        ratioTapChanger.setRegulating(false);
        assertFalse(ratioTapChanger.isRegulating());
        ratioTapChanger.setLoadTapChangingCapabilities(false);
        assertFalse(ratioTapChanger.hasLoadTapChangingCapabilities());
        ratioTapChanger.setLoadTapChangingCapabilities(true);
        assertTrue(ratioTapChanger.hasLoadTapChangingCapabilities());
        ratioTapChanger.setRegulating(true);
        assertTrue(ratioTapChanger.isRegulating());

        Terminal loadTerminal = network.getLoad("LD1").getTerminal();
        ratioTapChanger.setRegulationTerminal(loadTerminal);
        assertEquals(loadTerminal, ratioTapChanger.getRegulationTerminal());

        assertEquals(0.0, ratioTapChanger.getTargetDeadband());
        ratioTapChanger.setTargetDeadband(2.0);
        assertEquals(2.0, ratioTapChanger.getTargetDeadband());

        ratioTapChanger.newVoltageRegulation()
            .withMode(RegulationMode.VOLTAGE)
            .withRegulating(false)
            .withTerminal(loadTerminal)
            .withTargetValue(231.0)
            .withTargetDeadband(1.0)
            .build();
        assertEquals(231.0, ratioTapChanger.getRegulationValue());
        assertEquals(1.0, ratioTapChanger.getTargetDeadband());

        ratioTapChanger.setRegulationMode(RegulationMode.REACTIVE_POWER);
        assertEquals(RegulationMode.REACTIVE_POWER, ratioTapChanger.getRegulationMode());
        assertTrue(Double.isNaN(ratioTapChanger.getTargetV()));
        ratioTapChanger.setTargetV(Double.NaN);
        assertTrue(Double.isNaN(ratioTapChanger.getTargetV()));
        ratioTapChanger.setTargetV(240.0);
        assertEquals(RegulationMode.VOLTAGE, ratioTapChanger.getRegulationMode());
        assertEquals(240.0, ratioTapChanger.getTargetV());
        ratioTapChanger.setTargetV(241.0);
        assertEquals(241.0, ratioTapChanger.getTargetV());

        assertEquals("ratioTapChanger", ((Validable) ratioTapChanger).getMessageHeader().type());

        ratioTapChanger.remove();
        assertNull(twt.getRatioTapChanger());
    }

    //TODO: to remove when deprecated voltage regulation methods are removed.
    @Test
    void testRatioTapChangerLegacyRegulationAccessorsWithoutVoltageRegulation() {
        Network network = FourSubstationsNodeBreakerFactory.create();
        TwoWindingsTransformer twt = network.getTwoWindingsTransformer("TWT");
        twt.getRatioTapChanger().remove();
        RatioTapChanger ratioTapChanger = twt.newRatioTapChanger()
            .setLowTapPosition(0)
            .setTapPosition(0)
            .setLoadTapChangingCapabilities(true)
            .beginStep()
            .setRho(1)
            .endStep()
            .add();

        ratioTapChanger.removeVoltageRegulation();
        assertTrue(Double.isNaN(ratioTapChanger.getRegulationValue()));
        assertTrue(Double.isNaN(ratioTapChanger.getTargetDeadband()));
        assertTrue(Double.isNaN(ratioTapChanger.getTargetV()));
        assertNull(ratioTapChanger.getRegulationTerminal());
        assertFalse(ratioTapChanger.isRegulating());

        ratioTapChanger.setRegulationValue(230.0);
        assertEquals(230.0, ratioTapChanger.getVoltageRegulation().getTargetValue());
        ratioTapChanger.removeVoltageRegulation();

        ratioTapChanger.setTargetDeadband(1.5);
        assertEquals(1.5, ratioTapChanger.getVoltageRegulation().getTargetDeadband());
        ratioTapChanger.removeVoltageRegulation();

        ratioTapChanger.setRegulationMode(RegulationMode.VOLTAGE);
        assertEquals(RegulationMode.VOLTAGE, ratioTapChanger.getVoltageRegulation().getMode());
        ratioTapChanger.removeVoltageRegulation();

        ratioTapChanger.setRegulationMode(null);
        assertNull(ratioTapChanger.getVoltageRegulation().getMode());
        ratioTapChanger.removeVoltageRegulation();

        ratioTapChanger.setTargetV(235.0);
        assertEquals(235.0, ratioTapChanger.getVoltageRegulation().getTargetValue());
        ratioTapChanger.removeVoltageRegulation();

        Terminal loadTerminal = network.getLoad("LD1").getTerminal();
        ratioTapChanger.setRegulationTerminal(loadTerminal);
        assertEquals(loadTerminal, ratioTapChanger.getRegulationTerminal());
        ratioTapChanger.removeVoltageRegulation();

        ratioTapChanger.setRegulating(false);
        assertNull(ratioTapChanger.getVoltageRegulation());
        assertThrows(ValidationException.class, () -> ratioTapChanger.setRegulating(true));

        ratioTapChanger.remove();
        assertNull(twt.getRatioTapChanger());
        assertTrue(Double.isNaN(ratioTapChanger.getRegulationValue()));
    }

    @Test
    void removeExtension() {
        Network network = FourSubstationsNodeBreakerFactory.create();
        TwoWindingsTransformer twoWindingsTransformer = network.getTwoWindingsTransformer("TWT");
        testRemoveWithOneFeeder(twoWindingsTransformer, twoWindingsTransformer.newExtension(ConnectablePositionAdder.class).newFeeder1());
        testRemoveWithOneFeeder(twoWindingsTransformer, twoWindingsTransformer.newExtension(ConnectablePositionAdder.class).newFeeder2());
        twoWindingsTransformer.newExtension(TwoWindingsTransformerPhaseAngleClockAdder.class).withPhaseAngleClock(11).add();
        assertTrue(twoWindingsTransformer.removeExtension(TwoWindingsTransformerPhaseAngleClock.class));
        assertNull(twoWindingsTransformer.getExtension(TwoWindingsTransformerPhaseAngleClock.class));
        assertFalse(twoWindingsTransformer.removeExtension(TwoWindingsTransformerPhaseAngleClock.class));
    }

    private void testRemoveWithOneFeeder(TwoWindingsTransformer twoWindingsTransformer, ConnectablePositionAdder.FeederAdder feederAdder) {
        feederAdder.withOrder(1).add().add();
        assertTrue(twoWindingsTransformer.removeExtension(ConnectablePosition.class));
        assertNull(twoWindingsTransformer.getExtension(ConnectablePosition.class));
        assertFalse(twoWindingsTransformer.removeExtension(ConnectablePosition.class));
    }

    @Test
    void cgmesTapChangersAddExtensionAndRemoveExtensionUpdateResource() {
        NetworkStoreClient client = spy(new CachedNetworkStoreClient(new OfflineNetworkStoreClient()));
        Network network = FourSubstationsNodeBreakerFactory.create(new NetworkFactoryImpl(() -> client));
        TwoWindingsTransformer twt = network.getTwoWindingsTransformer("TWT");
        clearInvocations(client);

        twt.addExtension(CgmesTapChangers.class, new CgmesTapChangersImpl<>(twt));
        assertNotNull(((TwoWindingsTransformerImpl) twt).getResource().getAttributes().getCgmesTapChangerAttributesList());
        verify(client).updateTwoWindingsTransformers(any(), anyList(), any());

        clearInvocations(client);
        assertTrue(twt.removeExtension(CgmesTapChangers.class));
        assertNull(((TwoWindingsTransformerImpl) twt).getResource().getAttributes().getCgmesTapChangerAttributesList());
        verify(client).updateTwoWindingsTransformers(any(), anyList(), any());
    }

    @Test
    void phaseAngleClockRemoveExtensionUpdatesResource() {
        NetworkStoreClient client = spy(new CachedNetworkStoreClient(new OfflineNetworkStoreClient()));
        Network network = FourSubstationsNodeBreakerFactory.create(new NetworkFactoryImpl(() -> client));
        TwoWindingsTransformer twt = network.getTwoWindingsTransformer("TWT");
        twt.newExtension(TwoWindingsTransformerPhaseAngleClockAdder.class).withPhaseAngleClock(11).add();
        clearInvocations(client);
        assertTrue(twt.removeExtension(TwoWindingsTransformerPhaseAngleClock.class));
        assertNull(((TwoWindingsTransformerImpl) twt).getResource().getAttributes().getPhaseAngleClockAttributes());
        verify(client).updateTwoWindingsTransformers(any(), anyList(), any());
    }

    @Test
    void removeConnectablePositionUpdatesResource() {
        NetworkStoreClient client = spy(new CachedNetworkStoreClient(new OfflineNetworkStoreClient()));
        Network network = FourSubstationsNodeBreakerFactory.create(new NetworkFactoryImpl(() -> client));
        TwoWindingsTransformer twt = network.getTwoWindingsTransformer("TWT");
        twt.newExtension(ConnectablePositionAdder.class).newFeeder1().withOrder(3).add().add();
        clearInvocations(client);
        assertTrue(twt.removeExtension(ConnectablePosition.class));
        assertNull(twt.getExtension(ConnectablePosition.class));
        verify(client).updateTwoWindingsTransformers(any(UUID.class), anyList(), eq(null));
    }
}
