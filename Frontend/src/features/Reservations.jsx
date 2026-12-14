import { useEffect, useState } from "react";
import { query, request } from "../api/client";
import { useResource } from "../api/useResource";
import { Empty, Title } from "../components/Shared";
import { Pagination, Problem, Progress } from "../components/Feedback";

const actions = {
  PENDING: [
    ["Confirm reservation", "confirm"],
    ["Cancel reservation", "cancel"],
  ],
  CONFIRMED: [
    ["Check in", "check-in"],
    ["Cancel reservation", "cancel"],
  ],
  CHECKED_IN: [
    ["Start charging", "session/start"],
    ["Cancel reservation", "cancel"],
  ],
  CHARGING: [["Complete charging", "session/complete"]],
};

export function ReservationDetail({ id, token, revision, onChange }) {
  const base = "/reservations/" + id;
  const reservation = useResource(base, token, revision);
  const details = reservation.data;
  const charging = details?.status === "CHARGING";
  const hasSession = charging || details?.status === "COMPLETED";
  const [tick, setTick] = useState(0);
  const station = useResource(details && "/stations/" + details.stationId);
  const charger = useResource(details && "/chargers/" + details.chargerId);
  const session = useResource(
    hasSession && base + "/session",
    token,
    revision + tick,
  );
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  useEffect(() => {
    if (!charging) return;
    const interval = setInterval(() => setTick((value) => value + 1), 5000);
    return () => clearInterval(interval);
  }, [charging]);

  async function transition(action) {
    setBusy(true);
    setError(null);
    try {
      await request(base + "/" + action, { token, method: "POST" });
      onChange();
    } catch (failure) {
      setError(failure);
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="card bg-white p-5 mt-4">
      <Problem
        error={
          error ||
          reservation.error ||
          station.error ||
          charger.error ||
          session.error
        }
      />
      <Progress loading={reservation.loading && !details} />
      {details && (
        <>
          <h2 className="text-lg font-bold">Reservation #{details.id}</h2>
          <p>
            {station.data?.name} {charger.data?.code}
          </p>
          <p>
            {new Date(details.startsAt).toLocaleString()} –{" "}
            {new Date(details.endsAt).toLocaleString()}
          </p>
          <p className="font-bold" aria-label="Reservation status">
            {details.status}
          </p>
          {details.deadlineAt && (
            <p>
              Action deadline {new Date(details.deadlineAt).toLocaleString()}
            </p>
          )}
          <div className="flex flex-wrap gap-2 mt-3">
            {actions[details.status]?.map(([label, action]) => (
              <button
                className="btn"
                key={action}
                disabled={busy || reservation.loading}
                onClick={() => transition(action)}
              >
                {label}
              </button>
            ))}
          </div>
        </>
      )}
      {session.data && (
        <div className="mt-4">
          <h3 className="font-bold">Charging session</h3>
          <p>
            {session.data.status} · {session.data.durationSeconds} s ·{" "}
            {session.data.energyKwh} kWh
          </p>
          <p>
            Estimated cost {session.data.currency} {session.data.estimatedCost}
          </p>
        </div>
      )}
    </section>
  );
}

export default function Reservations({
  token,
  revision,
  onChange,
  initialId,
  activity = false,
}) {
  const [page, setPage] = useState(0);
  const [id, setId] = useState(initialId);
  const list = useResource(query("/reservations", { page }), token, revision);
  const rows = list.data?.items.filter(
    (row) => !activity || ["CHARGING", "COMPLETED"].includes(row.status),
  );
  return (
    <section>
      <Title title={activity ? "Charging activity" : "Your reservations"} />
      <Problem error={list.error} />
      <Progress loading={list.loading && !list.data} />
      {rows?.length === 0 && (
        <Empty
          text={
            activity
              ? "No charging sessions on this page."
              : "No reservations yet."
          }
        />
      )}
      <div className="mt-4 grid gap-2">
        {rows?.map((row) => (
          <button
            key={row.id}
            className="btn justify-start"
            aria-pressed={id === row.id}
            onClick={() => setId(row.id)}
          >
            #{row.id} · {new Date(row.startsAt).toLocaleString()} · {row.status}
          </button>
        ))}
      </div>
      <Pagination result={list.data} onPage={setPage} />
      {id && (
        <ReservationDetail
          key={id}
          id={id}
          token={token}
          revision={revision}
          onChange={onChange}
        />
      )}
    </section>
  );
}
