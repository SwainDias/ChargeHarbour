import {
  MapPin,
  ArrowUpRight,
  PlugZap,
  CalendarDays,
  BatteryCharging,
  ArrowRight,
  Zap,
  Clock3,
} from "lucide-react";
import { StationList } from "../components/Shared";

export default function Overview({
  bookings,
  stations,
  navigate,
  setSelected,
}) {
  const nextBooking = bookings.find(
    (booking) => booking.status === "Confirmed",
  );
  return (
    <>
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="mt-2 text-3xl font-extrabold tracking-[-.04em] md:text-[36px]">
            Good morning, Alex <span className="text-2xl">✳</span>
          </h1>
          <p className="mt-2 text-sm text-[#899a8e]">
            Your next charge is just around the corner.
          </p>
        </div>
        <button
          onClick={() => navigate("Find a station")}
          className="btn h-11 border-0 bg-[#1c5945] px-5 text-white hover:bg-[#164635]"
        >
          <MapPin size={16} /> Find a station <ArrowUpRight size={15} />
        </button>
      </div>
      <div className="mt-8 grid gap-4 sm:grid-cols-3">
        {[
          {
            icon: PlugZap,
            label: "Available nearby",
            value: "6",
            sub: "chargers ready to use",
            tone: "bg-[#ecf5df]",
          },
          {
            icon: CalendarDays,
            label: "Upcoming reservations",
            value: bookings.filter((b) => b.status === "Confirmed").length,
            sub: "your scheduled charges",
            tone: "bg-[#eff1df]",
          },
          {
            icon: BatteryCharging,
            label: "Energy charged",
            value: "48.6",
            unit: "kWh",
            sub: "across your sessions",
            tone: "bg-[#e4f1ed]",
          },
        ].map(({ icon: Icon, label, value, unit, sub, tone }) => (
          <div
            key={label}
            className="rounded-2xl border border-[#e7ece5] bg-white p-5"
          >
            <div className="flex items-start justify-between">
              <div
                className={`grid h-10 w-10 place-items-center rounded-xl text-[#4a7956] ${tone}`}
              >
                <Icon size={19} />
              </div>
              <ArrowUpRight size={16} className="text-[#becbc0]" />
            </div>
            <p className="mt-5 text-[13px] font-semibold text-[#819187]">
              {label}
            </p>
            <p className="mt-1 text-[30px] font-extrabold tracking-tight">
              {value}{" "}
              <span className="text-sm font-semibold text-[#9bab9e]">
                {unit}
              </span>
            </p>
            <p className="mt-1 text-xs text-[#a0afa3]">{sub}</p>
          </div>
        ))}
      </div>
      <div className="mt-7 grid gap-6 xl:grid-cols-[1.65fr_1fr]">
        <section>
          <div className="mb-4 flex items-center justify-between">
            <div>
              <h2 className="text-lg font-extrabold">Find your next charge</h2>
              <p className="mt-1 text-xs text-[#94a499]">
                Reliable charging, wherever you’re headed.
              </p>
            </div>
            <button
              onClick={() => navigate("Find a station")}
              className="text-xs font-bold text-[#4c805c]"
            >
              View all <ArrowRight className="ml-1 inline" size={14} />
            </button>
          </div>
          <StationList stations={stations.slice(0, 2)} onSelect={setSelected} />
        </section>
        <section>
          <div className="mb-4">
            <h2 className="text-lg font-extrabold">Your next reservation</h2>
            <p className="mt-1 text-xs text-[#94a499]">
              Everything you need for your next stop.
            </p>
          </div>
          <div className="rounded-2xl bg-[#1c4d3d] p-6 text-white">
            <div className="flex justify-between">
              <span className="rounded-full bg-white/10 px-3 py-1 text-[10px] font-bold uppercase tracking-wider text-[#c8e3c9]">
                Upcoming
              </span>
              <Zap size={19} className="text-[#c8ed83]" />
            </div>
            <h3 className="mt-8 text-xl font-bold">
              {nextBooking?.station || "No upcoming reservation"}
            </h3>
            <p className="mt-2 text-xs text-[#afc8b7]">
              {nextBooking?.charger || "Find a station to get started"}
            </p>
            <div className="mt-7 border-t border-white/15 pt-5">
              <div className="flex items-center gap-2 text-sm">
                <Clock3 size={16} className="text-[#c8ed83]" />
                {nextBooking?.date || "Choose a time that works for you"}
              </div>
              <button
                onClick={() => navigate("Reservations")}
                className="mt-6 flex w-full items-center justify-between rounded-xl bg-[#c9ee8b] px-4 py-3 text-xs font-bold text-[#254a35]"
              >
                View reservation <ArrowRight size={16} />
              </button>
            </div>
          </div>
        </section>
      </div>
    </>
  );
}
