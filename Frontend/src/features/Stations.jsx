import { Search } from "lucide-react";
import { Title, StationList } from "../components/Shared";

export default function Stations({
  search,
  setSearch,
  connector,
  setConnector,
  filtered,
  setSelected,
}) {
  return (
    <>
      <Title
        title="Find a charging station"
        sub="Explore available chargers and plan your next stop."
      />
      <div className="mt-7 flex flex-wrap gap-3">
        <label className="input h-12 flex-1 min-w-[220px] border-[#e2eae0] bg-white">
          <Search size={18} className="text-[#9baa9d]" />
          <input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search by station or city"
          />
        </label>
        <select
          aria-label="Connector type"
          value={connector}
          onChange={(e) => setConnector(e.target.value)}
          className="select h-12 border-[#e2eae0] bg-white text-[#58705e]"
        >
          <option>All connectors</option>
          <option>CCS2</option>
          <option>Type 2</option>
          <option>CHAdeMO</option>
        </select>
      </div>
      <p className="mb-4 mt-7 text-sm font-semibold text-[#809187]">
        {filtered.length} stations found
      </p>
      <StationList stations={filtered} onSelect={setSelected} />
    </>
  );
}
