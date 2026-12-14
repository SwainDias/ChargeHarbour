import { useEffect, useRef, useState } from "react";
import { query, request } from "../api/client";
import { useResource } from "../api/useResource";
import { Problem, Progress } from "../components/Feedback";

export default function ReservationDialog({
  chargerId,
  token,
  canReserve,
  revision,
  onClose,
  onCreated,
  onSignIn,
}) {
  const dialog = useRef(null);
  const [window, setWindow] = useState(null);
  const [selection, setSelection] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const charger = useResource("/chargers/" + chargerId, undefined, revision);
  const slots = useResource(
    window && query("/chargers/" + chargerId + "/slots", window),
    undefined,
    revision,
  );
  const availability = useResource(
    selection &&
      query("/chargers/" + chargerId + "/availability", {
        from: selection.slot.startsAt,
        to: selection.slot.endsAt,
      }),
    undefined,
    revision,
  );

  useEffect(() => {
    dialog.current.showModal();
  }, []);

  function findSlots(event) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const from = new Date(form.get("start"));
    const to = new Date(
      from.getTime() + Number(form.get("minutes")) * 60000 * 4,
    );
    setError(null);
    setSelection(null);
    setWindow({
      from: from.toISOString(),
      to: to.toISOString(),
      minutes: form.get("minutes"),
    });
  }

  async function reserve() {
    setBusy(true);
    setError(null);
    try {
      const { startsAt, endsAt } = selection.slot;
      const reservation = await request("/reservations", {
        method: "POST",
        token,
        key: selection.key,
        body: { chargerId, startsAt, endsAt },
      });
      onCreated(reservation);
    } catch (failure) {
      setError(failure);
    } finally {
      setBusy(false);
    }
  }

  return (
    <dialog
      ref={dialog}
      className="modal"
      aria-labelledby="slot-title"
      onCancel={(event) => {
        event.preventDefault();
        if (!busy) onClose();
      }}
    >
      <div className="modal-box">
        <div className="flex justify-between gap-4">
          <h2 id="slot-title" className="text-xl font-bold">
            Charging slots {charger.data?.code}
          </h2>
          <button className="btn btn-sm" onClick={onClose} disabled={busy}>
            Close
          </button>
        </div>
        <Progress
          loading={charger.loading || slots.loading || availability.loading}
        />
        <Problem
          error={error || charger.error || slots.error || availability.error}
        />
        {charger.data && (
          <p>
            {charger.data.connector} · {charger.data.powerKw} kW
          </p>
        )}
        <form className="mt-4 grid gap-3" onSubmit={findSlots}>
          <label className="grid gap-1">
            Search from (local time)
            <input
              type="datetime-local"
              step="1"
              name="start"
              required
              className="input w-full"
              disabled={busy}
            />
          </label>
          <label className="grid gap-1">
            Slot duration
            <select
              name="minutes"
              className="select w-full"
              defaultValue="30"
              disabled={busy}
            >
              {[15, 30, 60, 120].map((minutes) => (
                <option key={minutes} value={minutes}>
                  {minutes} minutes
                </option>
              ))}
            </select>
          </label>
          <button className="btn" disabled={busy}>
            Find slots
          </button>
        </form>
        {slots.data && (
          <div className="mt-4 grid gap-2">
            {slots.data.slots.map((slot) => (
              <button
                key={slot.startsAt}
                className="btn justify-start"
                aria-pressed={selection?.slot.startsAt === slot.startsAt}
                disabled={!slot.available || busy}
                onClick={() => {
                  setError(null);
                  setSelection((previous) =>
                    previous?.slot.startsAt === slot.startsAt
                      ? previous
                      : { slot, key: crypto.randomUUID() },
                  );
                }}
              >
                {new Date(slot.startsAt).toLocaleString()} ·{" "}
                {slot.reason.replaceAll("_", " ")}
              </button>
            ))}
          </div>
        )}
        {selection && availability.data && (
          <div className="mt-4">
            <p role="status">
              {availability.data.available
                ? "Slot is available"
                : availability.data.reason.replaceAll("_", " ")}
            </p>
            {canReserve && (
              <button
                className="btn btn-primary mt-3"
                disabled={
                  !availability.data.available ||
                  availability.loading ||
                  Boolean(availability.error) ||
                  busy
                }
                onClick={reserve}
              >
                Hold this slot
              </button>
            )}
            {!token && (
              <button className="btn mt-3" onClick={onSignIn}>
                Sign in to reserve
              </button>
            )}
          </div>
        )}
      </div>
    </dialog>
  );
}
