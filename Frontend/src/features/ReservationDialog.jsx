import { X, PlugZap, ArrowRight } from "lucide-react";

export default function ReservationDialog({ selected, setSelected, reserve }) {
  return (
    <div
      className="modal modal-open"
      role="dialog"
      aria-modal="true"
      aria-labelledby="booking-title"
    >
      <div className="modal-box rounded-3xl bg-white p-7">
        <button
          className="btn btn-sm btn-circle btn-ghost absolute right-4 top-4"
          onClick={() => setSelected(null)}
          aria-label="Close"
        >
          <X size={18} />
        </button>
        <span className="grid h-11 w-11 place-items-center rounded-xl bg-[#eaf3e7] text-[#4d8058]">
          <PlugZap />
        </span>
        <h2 id="booking-title" className="mt-5 text-2xl font-extrabold">
          Reserve a charger
        </h2>
        <p className="mt-2 text-sm text-[#8b9b8e]">
          {selected.name} · {selected.type}
        </p>
        <form onSubmit={reserve} className="mt-6 space-y-4">
          <label className="form-control block">
            <span className="mb-2 block text-xs font-bold">Date</span>
            <input
              required
              name="date"
              type="date"
              className="input w-full border-[#e2eae0] bg-white"
            />
          </label>
          <label className="form-control block">
            <span className="mb-2 block text-xs font-bold">Start time</span>
            <input
              required
              name="time"
              type="time"
              className="input w-full border-[#e2eae0] bg-white"
            />
          </label>
          <p className="text-xs leading-5 text-[#94a499]">
            This is a demo reservation stored in your current browser session.
          </p>
          <button className="btn w-full border-0 bg-[#1c5945] text-white hover:bg-[#164635]">
            Confirm reservation <ArrowRight size={16} />
          </button>
        </form>
      </div>
      <div
        className="modal-backdrop bg-black/40"
        onClick={() => setSelected(null)}
      />
    </div>
  );
}
