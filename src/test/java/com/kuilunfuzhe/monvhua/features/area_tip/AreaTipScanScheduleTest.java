package com.kuilunfuzhe.monvhua.features.area_tip;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AreaTipScanScheduleTest {
    @Test void pollingOnlyReturnsDuePlayersAndReschedulingReplacesPreviousEntry() {
        var schedule = new AreaTipScanSchedule();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        schedule.schedule(a, 5);
        schedule.schedule(b, 40);
        schedule.schedule(a, 10);
        schedule.schedule(a, 15);
        assertTrue(schedule.takeDue(14).isEmpty());
        assertEquals(List.of(a), schedule.takeDue(15));
        assertTrue(schedule.takeDue(39).isEmpty());
        assertEquals(List.of(b), schedule.takeDue(40));
        assertTrue(schedule.takeDue(100).isEmpty());
    }

    @Test void disconnectAndShutdownRemovePendingWorkAndAllowFreshSessions() {
        var schedule = new AreaTipScanSchedule();
        UUID player = UUID.randomUUID();
        schedule.schedule(player, 5);
        schedule.cancel(player);
        schedule.cancel(player);
        assertTrue(schedule.takeDue(100).isEmpty());
        schedule.schedule(player, 101);
        schedule.clear();
        assertTrue(schedule.takeDue(1000).isEmpty());
        schedule.schedule(player, 2);
        assertEquals(List.of(player), schedule.takeDue(2));
    }

    @Test void joinPhasesSpreadPlayersWithoutPerTickPlayerTraversal() {
        var schedule = new AreaTipScanSchedule();
        for (int i = 0; i < 200; i++) schedule.schedule(UUID.randomUUID(), 1 + i % 5);
        for (int tick = 1; tick <= 5; tick++) assertEquals(40, schedule.takeDue(tick).size());
        assertTrue(schedule.takeDue(6).isEmpty());
    }

    @Test void fiveTickIntervalStepsKeepJoinPhasesSeparatedOverRepeatedSchedules() {
        var schedule = new AreaTipScanSchedule();
        var phaseByPlayer = new java.util.HashMap<UUID, Integer>();
        for (int phase = 0; phase < 5; phase++) {
            UUID player = UUID.randomUUID();
            phaseByPlayer.put(player, phase);
            schedule.schedule(player, phase + 1);
        }
        for (int tick = 1; tick <= 400; tick++) {
            for (UUID player : schedule.takeDue(tick)) {
                int phase = phaseByPlayer.get(player);
                assertEquals(phase, (tick - 1) % 5);
                schedule.schedule(player, tick + 5 * (1 + (tick % 8)));
            }
        }
    }
}
