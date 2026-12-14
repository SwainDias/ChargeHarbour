import { connectors } from "./connectors";
import { useState } from "react";
import { query } from "../api/client";
import { useResource } from "../api/useResource";
import { Pagination, Problem, Progress } from "../components/Feedback";
import { Empty, Title } from "../components/Shared";

export default function Stations({ onReserve, revision, canReserve }) {
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(0);
  const [selected, setSelected] = useState(null);
  const [connector, setConnector] = useState("");
  const [chargerPage, setChargerPage] = useState(0);

  const list = useResource(
    query("/stations", { q: search, page }),
    undefined,
    revision,
  );
  const station = useResource(
    selected && "/stations/" + selected,
    undefined,
    revision,
  );
  const chargers = useResource(
    selected &&
      query("/stations/" + selected + "/chargers", {
        connector,
        page: chargerPage,
      }),
    undefined,
    revision,
  );

  return (
    <section>
      <Title title="Find a charging station" />
      <label className="mt-5 grid gap-1 max-w-sm">
        Search by station or city
        <input
          className="input w-full"
          value={search}
          maxLength={100}
          onChange={(event) => {
            setSearch(event.target.value);
            setPage(0);
            setSelected(null);
          }}
        />
      </label>
      <Problem error={list.error} />
      <Progress loading={list.loading} />
      {list.data?.items.length === 0 && (
        <Empty text="No stations match your search." />
      )}
      <div className="mt-5 grid gap-3 md:grid-cols-2">
        {list.data?.items.map((item) => (
          <article className="card bg-white p-5" key={item.id}>
            <h2 className="font-bold">{item.name}</h2>
            <p className="text-sm">
              {item.address}, {item.city}
            </p>
            <button
              className="btn btn-outline mt-3"
              onClick={() => {
                setSelected(item.id);
                setConnector("");
                setChargerPage(0);
              }}
            >
              View chargers at {item.name}
            </button>
          </article>
        ))}
      </div>
      <Pagination result={list.data} onPage={setPage} />
      {selected && (
        <section className="mt-8">
          <Problem error={station.error || chargers.error} />
          <Progress loading={station.loading || chargers.loading} />
          {station.data && (
            <h2 className="text-xl font-bold">
              {station.data.name} · {station.data.powerLimitKw} kW site limit
            </h2>
          )}
          <label className="mt-3 grid gap-1 max-w-xs">
            Connector
            <select
              className="select"
              value={connector}
              onChange={(event) => {
                setConnector(event.target.value);
                setChargerPage(0);
              }}
            >
              <option value="">All connectors</option>
              {connectors.map((value) => (
                <option key={value}>{value}</option>
              ))}
            </select>
          </label>
          {chargers.data?.items.length === 0 && (
            <Empty text="No chargers match this connector." />
          )}
          <div className="mt-4 grid gap-3">
            {chargers.data?.items.map((charger) => (
              <article className="card bg-white p-4" key={charger.id}>
                <strong>{charger.code}</strong>
                <p>
                  {charger.connector} · {charger.powerKw} kW ·{" "}
                  {charger.currency} {charger.pricePerKwh}/kWh
                </p>
                <p>{charger.status}</p>
                <button
                  className="btn btn-outline mt-2"
                  onClick={() => onReserve(charger.id)}
                >
                  {canReserve ? "Check slots for " : "View slots for "}
                  {charger.code}
                </button>
              </article>
            ))}
          </div>
          <Pagination result={chargers.data} onPage={setChargerPage} />
        </section>
      )}
    </section>
  );
}
