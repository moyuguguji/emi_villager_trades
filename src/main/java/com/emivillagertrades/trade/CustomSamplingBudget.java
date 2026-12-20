package com.emivillagertrades.trade;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Tracks execution time and circuit-breaker state while simulating unknown third-party
 * {@code ItemListing} implementations during a single extraction pass.
 */
public final class CustomSamplingBudget {
    private final int maxAttempts;
    private final long slowThresholdNanos;
    private final long totalBudgetNanos;

    private final Set<Class<?>> slowClasses = new HashSet<>();
    private final Set<Class<?>> failingClasses = new HashSet<>();

    private long spentNanos = 0L;
    private boolean budgetWarned = false;

    public CustomSamplingBudget(int maxAttempts, long slowThresholdMs, long totalBudgetMs) {
        this.maxAttempts = Math.max(1, maxAttempts);
        this.slowThresholdNanos = TimeUnit.MILLISECONDS.toNanos(Math.max(1L, slowThresholdMs));
        this.totalBudgetNanos = totalBudgetMs <= 0L ? Long.MAX_VALUE : TimeUnit.MILLISECONDS.toNanos(totalBudgetMs);
    }

    public boolean isBudgetExhausted() {
        return spentNanos >= totalBudgetNanos;
    }

    public boolean markBudgetWarnedOnce() {
        if (budgetWarned) {
            return false;
        }
        budgetWarned = true;
        return true;
    }

    public boolean isFailingClass(Class<?> listingClass) {
        return failingClasses.contains(listingClass);
    }

    public boolean isSlowClass(Class<?> listingClass) {
        return slowClasses.contains(listingClass);
    }

    public int allowedAttemptsFor(Class<?> listingClass) {
        if (isBudgetExhausted() || isFailingClass(listingClass)) {
            return 0;
        }
        return isSlowClass(listingClass) ? 1 : maxAttempts;
    }

    public boolean allowBiomeProbe(Class<?> listingClass) {
        return !isBudgetExhausted() && !isSlowClass(listingClass) && !isFailingClass(listingClass);
    }

    /**
     * Records one simulation call duration and updates circuit-breaker flags.
     *
     * @return {@code true} if this call exceeded the slow threshold (caller should stop further retries for this listing).
     */
    public boolean recordSample(Class<?> listingClass, long elapsedNanos, boolean threwException) {
        spentNanos += Math.max(0L, elapsedNanos);
        if (threwException) {
            failingClasses.add(listingClass);
            return true;
        }
        if (elapsedNanos >= slowThresholdNanos) {
            slowClasses.add(listingClass);
            return true;
        }
        return false;
    }

    public long getSpentMillis() {
        return TimeUnit.NANOSECONDS.toMillis(spentNanos);
    }
}
