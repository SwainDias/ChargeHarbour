import { ArrowUpRight } from "lucide-react";

export function Title({ title, sub }) {
  return (
    <div>
      <h1 className="text-3xl font-extrabold tracking-[-.04em]">{title}</h1>
      <p className="mt-2 text-sm text-[#899a8e]">{sub}</p>
    </div>
  );
}
export function Empty({ text }) {
  return (
    <div className="rounded-2xl border border-[#e7ece5] bg-white p-10 text-center text-sm text-[#91a195]">
      {text}
    </div>
  );
}
export function StationList({ stations, onSelect }) {
  return (
    <div className="space-y-3">
      {stations.length ? (
        stations.map((s) => (
          <div
            key={s.name}
            className="flex flex-wrap items-center gap-4 rounded-2xl border border-[#e7ece5] bg-white p-4"
          >
            <div
              className={`grid h-[68px] w-[68px] shrink-0 place-items-center rounded-xl text-3xl ${s.color}`}
            >
              {s.icon}
            </div>
            <div className="min-w-[190px] flex-1">
              <div className="flex flex-wrap items-center gap-2">
                <h3 className="text-sm font-extrabold">{s.name}</h3>
                <span className="rounded-full bg-[#e9f4e4] px-2 py-1 text-[10px] font-bold text-[#5d9267]">
                  {s.available} available
                </span>
              </div>
              <p className="mt-1.5 text-xs text-[#98a89b]">{s.address}</p>
              <p className="mt-2 text-[11px] font-semibold text-[#6f8875]">
                {s.power} <span className="mx-1 text-[#c4d0c5]">·</span>{" "}
                {s.type} <span className="mx-1 text-[#c4d0c5]">·</span>{" "}
                {s.distance}
              </p>
            </div>
            <button
              onClick={() => onSelect(s)}
              className="btn btn-sm h-10 border-[#e1e9df] bg-white px-4 text-xs font-bold text-[#3b6e4c] hover:bg-[#eff7ec]"
            >
              Reserve <ArrowUpRight size={14} />
            </button>
          </div>
        ))
      ) : (
        <Empty text="No stations match your search." />
      )}
    </div>
  );
}
