package com.swain.ChargeHarbour.service;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

record ReservationWindow(Instant startsAt, Instant endsAt) {

    static final long MIN_SLOT_MINUTES = 15;
    static final long MAX_SLOT_MINUTES = 480;
    private static final Duration HORIZON = Duration.ofDays(30);

    static ReservationWindow booking(Instant startsAt, Instant endsAt, Instant now) {
        validate(startsAt, endsAt, now, Duration.ofMinutes(MAX_SLOT_MINUTES));
        return new ReservationWindow(startsAt, endsAt);
    }

    static ReservationWindow search(Instant startsAt, Instant endsAt, Instant now) {
        validate(startsAt, endsAt, now, Duration.ofDays(1));
        return new ReservationWindow(startsAt, endsAt);
    }

    static Instant earlier(Instant first, Instant second) {
        return first.isBefore(second) ? first : second;
    }

    private static void validate(Instant startsAt, Instant endsAt, Instant now, Duration maximum) {
        if (!startsAt.equals(startsAt.truncatedTo(ChronoUnit.MILLIS))
                || !endsAt.equals(endsAt.truncatedTo(ChronoUnit.MILLIS))) {
            throw invalid("Provide timestamps with at most millisecond precision");
        }
        if (startsAt.isBefore(now) || endsAt.isAfter(now.plus(HORIZON))) {
            throw invalid("The window must be within the next 30 days");
        }
        var duration = Duration.between(startsAt, endsAt);
        if (duration.compareTo(Duration.ofMinutes(MIN_SLOT_MINUTES)) < 0 || duration.compareTo(maximum) > 0) {
            throw invalid("The window must be at least 15 minutes and at most " + maximum.toHours() + " hours");
        }
    }

    private static ApiException invalid(String detail) {
        return ApiException.invalid("INVALID_WINDOW", detail);
    }
}
