import { useState } from "react";
import { X } from "lucide-react";
import AppLayout from "./layouts/AppLayout";
import { stations, initialBookings } from "./data/demo";
import Overview from "./features/Overview";
import Stations from "./features/Stations";
import Reservations from "./features/Reservations";
import ChargingActivity from "./features/Activity";
import Management from "./features/Management";
import ReservationDialog from "./features/ReservationDialog";

function App() {
  const [page, setPage] = useState("Overview");
  const [search, setSearch] = useState("");
  const [connector, setConnector] = useState("All connectors");
  const [bookings, setBookings] = useState(initialBookings);
  const [selected, setSelected] = useState(null);
  const [mobile, setMobile] = useState(false);
  const [notice, setNotice] = useState("");
  const filtered = stations.filter(
    (s) =>
      (s.name + " " + s.address).toLowerCase().includes(search.toLowerCase()) &&
      (connector === "All connectors" ||
        s.type.toLowerCase().includes(connector.toLowerCase())),
  );
  const navigate = (name) => {
    setPage(name);
    setMobile(false);
    setNotice("");
  };
  const reserve = (e) => {
    e.preventDefault();
    const form = new FormData(e.currentTarget);
    setBookings([
      {
        id: crypto.randomUUID(),
        station: selected.name,
        date: form.get("date") + " · " + form.get("time"),
        charger: selected.type + " · " + selected.power,
        status: "Confirmed",
      },
      ...bookings,
    ]);
    setSelected(null);
    setNotice("Your demo reservation has been added.");
    setPage("Reservations");
  };
  return (
    <div className="min-h-screen lg:flex">
      <AppLayout
        page={page}
        navigate={navigate}
        mobile={mobile}
        setMobile={setMobile}
        setNotice={setNotice}
      >
        <div className="mx-auto max-w-[1450px] px-5 py-8 md:px-10 md:py-10">
          {notice && (
            <div className="alert mb-6 border-0 bg-[#e8f3e2] text-sm">
              <span>{notice}</span>
              <button onClick={() => setNotice("")} aria-label="Dismiss">
                <X size={16} />
              </button>
            </div>
          )}
          {page === "Overview" && (
            <Overview
              bookings={bookings}
              stations={stations}
              navigate={navigate}
              setSelected={setSelected}
            />
          )}
          {page === "Find a station" && (
            <Stations
              search={search}
              setSearch={setSearch}
              connector={connector}
              setConnector={setConnector}
              filtered={filtered}
              setSelected={setSelected}
            />
          )}
          {page === "Reservations" && (
            <Reservations bookings={bookings} setBookings={setBookings} />
          )}
          {page === "Charging activity" && <ChargingActivity />}
          {page === "Station management" && <Management stations={stations} />}
        </div>
      </AppLayout>
      {selected && (
        <ReservationDialog
          selected={selected}
          setSelected={setSelected}
          reserve={reserve}
        />
      )}
    </div>
  );
}
export default App;
