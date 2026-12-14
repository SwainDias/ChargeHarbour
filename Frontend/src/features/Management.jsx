import { useState } from "react";
import { query, request } from "../api/client";
import { useResource } from "../api/useResource";
import { Pagination, Problem, Progress } from "../components/Feedback";
import { Title } from "../components/Shared";
import { ReservationDetail } from "./Reservations";
import { connectors } from "./connectors";

const statuses = ["AVAILABLE", "OFFLINE", "MAINTENANCE"];

function SettingsForm({ type, record, onSave, busy }) {
  const station = type === "station";
  const fields = station
    ? [
        { name: "name", label: "Station name", maxLength: 120 },
        { name: "address", label: "Address", maxLength: 255 },
        { name: "city", label: "City", maxLength: 100 },
        { name: "powerLimitKw", label: "Site power limit (kW)", min: 0.01 },
      ]
    : [
        { name: "powerKw", label: "Charger power (kW)", min: 0.01 },
        { name: "pricePerKwh", label: "Price per kWh", min: 0 },
      ];

  function submit(event) {
    event.preventDefault();
    const { code, ...settings } = Object.fromEntries(
      new FormData(event.currentTarget),
    );
    if (station) {
      settings.active = settings.active === "on";
      settings.powerLimitKw = Number(settings.powerLimitKw);
    } else {
      settings.powerKw = Number(settings.powerKw);
      settings.pricePerKwh = Number(settings.pricePerKwh);
    }
    onSave(record ? settings : { code, settings });
  }

  return (
    <form onSubmit={submit} className="card bg-white p-5 grid gap-3">
      <fieldset disabled={busy} className="grid gap-3">
        <legend className="font-bold mb-2">
          {record ? "Edit" : "Add"} {type}
        </legend>
        {!record && (
          <label className="grid gap-1">
            Code
            <input
              name="code"
              className="input w-full"
              required
              pattern="[A-Z0-9][A-Z0-9\-]{0,31}"
            />
          </label>
        )}
        {fields.map(({ name, label, maxLength, min }) => (
          <label key={name} className="grid gap-1">
            {label}
            <input
              className="input w-full"
              name={name}
              defaultValue={record?.[name]}
              required
              type={min === undefined ? "text" : "number"}
              min={min}
              max={min === undefined ? undefined : 999999.99}
              step={min === undefined ? undefined : "0.01"}
              maxLength={maxLength}
            />
          </label>
        ))}
        {station ? (
          <label className="flex gap-2">
            <input
              name="active"
              type="checkbox"
              className="checkbox"
              defaultChecked={record?.active ?? true}
            />{" "}
            Active
          </label>
        ) : (
          <>
            <label className="grid gap-1">
              Connector
              <select
                className="select"
                name="connector"
                defaultValue={record?.connector}
              >
                {connectors.map((value) => (
                  <option key={value}>{value}</option>
                ))}
              </select>
            </label>
            <label className="grid gap-1">
              Status
              <select
                className="select"
                name="status"
                defaultValue={record?.status}
              >
                {statuses.map((value) => (
                  <option key={value}>{value}</option>
                ))}
              </select>
            </label>
          </>
        )}
        <button className="btn btn-primary">
          {record ? "Save" : "Add"} {type}
        </button>
      </fieldset>
    </form>
  );
}

export default function Management({ token, revision, onChange }) {
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState("");
  const [stationId, setStationId] = useState(null);
  const [chargerPage, setChargerPage] = useState(0);
  const [reservationPage, setReservationPage] = useState(0);
  const [charger, setCharger] = useState(null);
  const [reservationId, setReservationId] = useState(null);
  const [editor, setEditor] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [notice, setNotice] = useState("");
  const list = useResource(
    query("/admin/stations", { q: search, page }),
    token,
    revision,
  );
  const station = useResource(
    stationId && "/stations/" + stationId,
    undefined,
    revision,
  );
  const chargers = useResource(
    stationId &&
      query("/stations/" + stationId + "/chargers", { page: chargerPage }),
    undefined,
    revision,
  );
  const base = "/admin/stations/" + stationId;
  const dashboard = useResource(
    stationId && base + "/dashboard",
    token,
    revision,
  );
  const reservations = useResource(
    stationId && query(base + "/reservations", { page: reservationPage }),
    token,
    revision,
  );

  function selectStation(id) {
    setStationId(id);
    setChargerPage(0);
    setReservationPage(0);
    setReservationId(null);
    setEditor(null);
    setError(null);
  }

  async function save(path, method, body) {
    setBusy(true);
    setNotice("");
    setError(null);
    try {
      await request(path, { token, method, body });
      setNotice("Changes saved.");
      setEditor(null);
      onChange();
    } catch (failure) {
      setError(failure);
    } finally {
      setBusy(false);
    }
  }

  function saveSettings(body) {
    if (editor === "new-station") return save("/admin/stations", "POST", body);
    if (editor === "edit-station") return save(base, "PUT", body);
    if (editor === "new-charger") return save(base + "/chargers", "POST", body);
    return save("/admin/chargers/" + charger.id, "PUT", body);
  }

  const stationEditor = editor?.endsWith("station");
  return (
    <section>
      <Title title="Station management" />
      <Problem
        error={
          error ||
          list.error ||
          station.error ||
          dashboard.error ||
          chargers.error ||
          reservations.error
        }
      />
      <Progress
        loading={
          list.loading ||
          station.loading ||
          chargers.loading ||
          dashboard.loading ||
          reservations.loading
        }
      />
      {notice && <p role="status">{notice}</p>}
      <label className="mt-4 grid gap-1 max-w-sm">
        Search stations
        <input
          className="input w-full"
          value={search}
          maxLength={100}
          onChange={(event) => {
            setSearch(event.target.value);
            setPage(0);
          }}
        />
      </label>
      <div className="my-4 flex flex-wrap gap-2">
        <button
          className="btn btn-primary"
          disabled={busy}
          onClick={() => setEditor("new-station")}
        >
          New station
        </button>
        {list.data?.items.map((item) => (
          <button
            key={item.id}
            className="btn"
            disabled={busy}
            aria-pressed={stationId === item.id}
            onClick={() => selectStation(item.id)}
          >
            Manage {item.name}
          </button>
        ))}
      </div>
      <Pagination result={list.data} onPage={setPage} />
      {station.data && (
        <section className="card bg-white p-5 my-5">
          <h2 className="text-xl font-bold">{station.data.name}</h2>
          {dashboard.data && (
            <div className="mt-2">
              <p>
                {dashboard.data.operationalChargers} / {dashboard.data.chargers}{" "}
                operational chargers
              </p>
              <p>
                {dashboard.data.activeSessions} active sessions ·{" "}
                {dashboard.data.completedSessions} completed sessions
              </p>
              <p>
                {dashboard.data.completedEnergyKwh} kWh delivered ·{" "}
                {dashboard.data.currency} {dashboard.data.estimatedCost}{" "}
                estimated cost
              </p>
              <p>
                {Object.entries(dashboard.data.reservations)
                  .map(([status, count]) => status + " " + count)
                  .join(" · ")}
              </p>
            </div>
          )}
          <div className="flex gap-2 mt-3">
            <button
              className="btn"
              disabled={busy}
              onClick={() => setEditor("edit-station")}
            >
              Edit station
            </button>
            <button
              className="btn"
              disabled={busy}
              onClick={() => setEditor("new-charger")}
            >
              New charger
            </button>
          </div>
        </section>
      )}
      {editor && (
        <SettingsForm
          key={editor + (charger?.id ?? "")}
          busy={busy}
          onSave={saveSettings}
          type={stationEditor ? "station" : "charger"}
          record={
            editor === "edit-station"
              ? station.data
              : editor === "edit-charger"
                ? charger
                : null
          }
        />
      )}
      {chargers.data?.items.map((item) => (
        <article
          key={item.id}
          className="card bg-white p-4 mt-3 flex-row flex-wrap items-center gap-3"
        >
          <strong>
            {item.code} · {item.connector}
          </strong>
          <label>
            Status for {item.code}{" "}
            <select
              className="select select-sm"
              value={item.status}
              disabled={busy || chargers.loading}
              onChange={(event) =>
                save("/admin/chargers/" + item.id + "/status", "PATCH", {
                  status: event.target.value,
                })
              }
            >
              {statuses.map((value) => (
                <option key={value}>{value}</option>
              ))}
            </select>
          </label>
          <button
            className="btn btn-sm"
            disabled={busy}
            onClick={() => {
              setCharger(item);
              setEditor("edit-charger");
            }}
          >
            Edit {item.code}
          </button>
        </article>
      ))}
      <Pagination result={chargers.data} onPage={setChargerPage} />
      {stationId && (
        <section className="mt-5">
          <h2 className="font-bold">Station reservations</h2>
          {reservations.data?.items.length === 0 && <p>No reservations yet.</p>}
          {reservations.data?.items.map((item) => (
            <button
              key={item.id}
              className="btn mt-2 mr-2"
              onClick={() => setReservationId(item.id)}
            >
              Reservation #{item.id} · {item.status}
            </button>
          ))}
          <Pagination result={reservations.data} onPage={setReservationPage} />
          {reservationId && (
            <ReservationDetail
              key={reservationId}
              id={reservationId}
              token={token}
              revision={revision}
              onChange={onChange}
            />
          )}
        </section>
      )}
    </section>
  );
}
