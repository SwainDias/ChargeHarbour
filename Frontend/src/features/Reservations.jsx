import { Title, Empty } from "../components/Shared";

export default function Reservations({ bookings, setBookings }) {
  return (
    <>
      <Title
        title="Your reservations"
        sub="Keep track of your upcoming charging stops."
      />
      <div className="mt-7 space-y-3">
        {bookings.length ? (
          bookings.map((b) => (
            <div
              key={b.id}
              className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-[#e7ece5] bg-white p-6"
            >
              <div>
                <div className="flex items-center gap-3">
                  <h3 className="font-bold">{b.station}</h3>
                  <span className="badge border-0 bg-[#eaf5e4] text-xs text-[#54845a]">
                    {b.status}
                  </span>
                </div>
                <p className="mt-2 text-sm text-[#8c9d91]">
                  {b.date} · {b.charger}
                </p>
                <p className="mt-2 text-xs text-[#adbaaf]">{b.id}</p>
              </div>
              {b.status === "Confirmed" && (
                <button
                  onClick={() =>
                    setBookings(
                      bookings.map((item) =>
                        item.id === b.id
                          ? { ...item, status: "Cancelled" }
                          : item,
                      ),
                    )
                  }
                  className="btn btn-sm border-[#e2eae0] bg-white text-[#718679]"
                >
                  Cancel reservation
                </button>
              )}
            </div>
          ))
        ) : (
          <Empty text="You have no reservations yet." />
        )}
      </div>
    </>
  );
}
