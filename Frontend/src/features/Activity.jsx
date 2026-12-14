import { Title } from "../components/Shared";

export default function Activity() {
  return (
    <>
      <Title
        title="Charging activity"
        sub="A look at your recent charging sessions."
      />
      <div className="mt-7 overflow-x-auto rounded-2xl border border-[#e7ece5] bg-white">
        <table className="table">
          <thead>
            <tr>
              <th>Station</th>
              <th>Date</th>
              <th>Duration</th>
              <th>Energy</th>
              <th>Cost</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              <td className="font-bold">BKC Charge Harbour</td>
              <td>12 Dec 2026</td>
              <td>42 min</td>
              <td>28.4 kWh</td>
              <td>₹511.20</td>
              <td>
                <span className="badge border-0 bg-[#eaf5e4] text-[#54845a]">
                  Completed
                </span>
              </td>
            </tr>
            <tr>
              <td className="font-bold">Powai Charge Harbour</td>
              <td>4 Dec 2026</td>
              <td>55 min</td>
              <td>20.2 kWh</td>
              <td>₹242.40</td>
              <td>
                <span className="badge border-0 bg-[#eaf5e4] text-[#54845a]">
                  Completed
                </span>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </>
  );
}
