import {
  Zap,
  LayoutDashboard,
  MapPin,
  CalendarDays,
  Activity,
  Bell,
  ChevronDown,
  Menu,
  CircleHelp,
  Gauge,
} from "lucide-react";

const nav = [
  { name: "Overview", icon: LayoutDashboard },
  { name: "Find a station", icon: MapPin },
  { name: "Reservations", icon: CalendarDays },
  { name: "Charging activity", icon: Activity },
  { name: "Station management", icon: Gauge },
];

export default function AppLayout({
  page,
  navigate,
  mobile,
  setMobile,
  setNotice,
  children,
}) {
  return (
    <>
      {mobile && (
        <div
          className="fixed inset-0 z-30 bg-black/30 lg:hidden"
          onClick={() => setMobile(false)}
        />
      )}
      <aside
        className={`fixed inset-y-0 left-0 z-40 flex w-[250px] flex-col border-r border-[#e8ede7] bg-white px-5 py-7 transition-transform lg:sticky lg:top-0 lg:h-screen lg:translate-x-0 ${mobile ? "translate-x-0" : "-translate-x-full"}`}
      >
        <div className="brand flex items-center gap-3 px-2 text-[18px] font-extrabold tracking-tight">
          <span className="grid h-10 w-10 place-items-center rounded-xl bg-[#184f3e] text-[#d2f27e]">
            <Zap size={21} fill="currentColor" />
          </span>
          chargeharbour
        </div>
        <div className="mt-12 px-3 text-[10px] font-bold uppercase tracking-[.18em] text-[#9aa99f]">
          Workspace
        </div>
        <nav className="mt-3 space-y-1">
          {nav.map(({ name, icon: Icon }) => (
            <button
              key={name}
              onClick={() => navigate(name)}
              className={`flex w-full items-center gap-3 rounded-xl px-3 py-3 text-left text-[13px] font-semibold transition ${page === name ? "bg-[#eaf3e7] text-[#285f45]" : "text-[#75867b] hover:bg-[#f5f8f4]"}`}
            >
              <Icon size={18} />
              {name}
            </button>
          ))}
        </nav>
        <div className="mt-auto rounded-2xl bg-[#f1f5ed] p-4">
          <div className="grid h-9 w-9 place-items-center rounded-full bg-white text-[#4d765c]">
            <CircleHelp size={18} />
          </div>
          <p className="mt-3 text-sm font-bold">Need a hand?</p>
          <p className="mt-1 text-xs leading-5 text-[#829187]">
            Explore the charging experience with demo data.
          </p>
        </div>
        <div className="mt-5 flex items-center gap-3 border-t border-[#eef1ed] px-1 pt-5">
          <div className="grid h-10 w-10 place-items-center rounded-full bg-[#e5e8cf] text-sm font-bold">
            AD
          </div>
          <div className="min-w-0 flex-1">
            <p className="text-sm font-bold">Alex Driver</p>
            <p className="text-xs text-[#98a59c]">Demo account</p>
          </div>
          <ChevronDown size={16} className="text-[#91a096]" />
        </div>
      </aside>
      <main className="min-w-0 flex-1">
        <header className="flex h-[78px] items-center justify-between border-b border-[#e5ebe3] bg-[#f9fbf8] px-5 md:px-10">
          <div className="flex items-center gap-3">
            <button
              onClick={() => setMobile(true)}
              className="lg:hidden"
              aria-label="Open menu"
            >
              <Menu />
            </button>
            <span className="text-sm font-semibold text-[#839287]">
              Workspace
            </span>
            <span className="text-[#c7d0c8]">/</span>
            <span className="text-sm font-bold">{page}</span>
          </div>
          <div className="flex items-center gap-5">
            <span className="hidden rounded-full bg-[#e7f2e3] px-3 py-1.5 text-xs font-bold text-[#54875d] sm:block">
              <span className="mr-1.5 inline-block h-2 w-2 rounded-full bg-[#83b75e]" />
              Demo mode
            </span>
            <button
              aria-label="Notifications"
              onClick={() => setNotice("You’re all caught up.")}
              className="text-[#64796b]"
            >
              <Bell size={19} />
            </button>
            <div className="h-9 w-9 rounded-full bg-[#dce7d4] grid place-items-center text-xs font-bold">
              AD
            </div>
          </div>
        </header>
        {children}
      </main>
    </>
  );
}
