import { Gauge } from "lucide-react";
import { Title } from "../components/Shared";

export default function Management({ stations }) {
  return (
    <>
      <Title
        title="Station management"
        sub="A snapshot of your charging network."
      />
      <div className="mt-7 grid gap-4 md:grid-cols-3">
        {stations.map((s) => (
          <div
            key={s.name}
            className="rounded-2xl border border-[#e7ece5] bg-white p-6"
          >
            <div className="flex justify-between">
              <span className="grid h-11 w-11 place-items-center rounded-xl bg-[#eaf3e7] text-[#54845a]">
                <Gauge size={21} />
              </span>
              <span className="badge border-0 bg-[#eaf5e4] text-[#54845a]">
                Operational
              </span>
            </div>
            <h3 className="mt-5 font-bold">{s.name}</h3>
            <p className="mt-1 text-xs text-[#94a499]">{s.address}</p>
            <div className="mt-6 flex justify-between border-t border-[#edf1ec] pt-4 text-sm">
              <span className="text-[#8d9e91]">Available chargers</span>
              <strong>
                {s.available} / {s.total}
              </strong>
            </div>
          </div>
        ))}
      </div>
    </>
  );
}
