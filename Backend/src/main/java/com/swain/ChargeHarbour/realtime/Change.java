package com.swain.ChargeHarbour.realtime;

import java.time.Instant;

public record Change(String type, long stationId, Long chargerId, Long reservationId, Long sessionId,
                     String status, Long ownerId, Instant occurredAt) {
}
