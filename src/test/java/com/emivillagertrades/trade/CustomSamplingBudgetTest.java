package com.emivillagertrades.trade;

import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CustomSamplingBudgetTest {

    private static final class FastDummy {}
    private static final class SlowDummy {}
    private static final class BrokenDummy {}

    @Test
    void fastClassKeepsFullAttemptsAndBiomeProbe() {
        CustomSamplingBudget budget = new CustomSamplingBudget(3, 50, 500);
        assertEquals(3, budget.allowedAttemptsFor(FastDummy.class));
        assertTrue(budget.allowBiomeProbe(FastDummy.class));

        boolean stop = budget.recordSample(FastDummy.class, TimeUnit.MILLISECONDS.toNanos(2), false);
        assertFalse(stop);
        assertFalse(budget.isSlowClass(FastDummy.class));
        assertEquals(3, budget.allowedAttemptsFor(FastDummy.class));
        assertTrue(budget.allowBiomeProbe(FastDummy.class));
    }

    @Test
    void slowClassTripsCircuitBreakerToSingleAttemptAndNoBiomeProbe() {
        CustomSamplingBudget budget = new CustomSamplingBudget(4, 50, 500);

        boolean stop = budget.recordSample(SlowDummy.class, TimeUnit.MILLISECONDS.toNanos(60), false);
        assertTrue(stop);
        assertTrue(budget.isSlowClass(SlowDummy.class));
        assertEquals(1, budget.allowedAttemptsFor(SlowDummy.class));
        assertFalse(budget.allowBiomeProbe(SlowDummy.class));
    }

    @Test
    void failingClassIsBlockedFromFutureAttempts() {
        CustomSamplingBudget budget = new CustomSamplingBudget(3, 50, 500);

        boolean stop = budget.recordSample(BrokenDummy.class, TimeUnit.MILLISECONDS.toNanos(1), true);
        assertTrue(stop);
        assertTrue(budget.isFailingClass(BrokenDummy.class));
        assertEquals(0, budget.allowedAttemptsFor(BrokenDummy.class));
        assertFalse(budget.allowBiomeProbe(BrokenDummy.class));
    }

    @Test
    void exhaustingTotalBudgetStopsAllFurtherSampling() {
        CustomSamplingBudget budget = new CustomSamplingBudget(3, 50, 100);
        budget.recordSample(SlowDummy.class, TimeUnit.MILLISECONDS.toNanos(120), false);

        assertTrue(budget.isBudgetExhausted());
        assertEquals(0, budget.allowedAttemptsFor(FastDummy.class));
        assertFalse(budget.allowBiomeProbe(FastDummy.class));
        assertTrue(budget.markBudgetWarnedOnce());
        assertFalse(budget.markBudgetWarnedOnce());
    }
}
