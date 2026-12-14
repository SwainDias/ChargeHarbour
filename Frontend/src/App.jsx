import { useCallback, useState } from "react";
import AppLayout from "./layouts/AppLayout";
import Account from "./features/Account";
import Stations from "./features/Stations";
import Overview from "./features/Overview";
import ReservationDialog from "./features/ReservationDialog";
import Reservations from "./features/Reservations";
import Management from "./features/Management";
import { Problem, Progress } from "./components/Feedback";
import { useSession } from "./api/useSession";
import { useLiveUpdates } from "./api/useLiveUpdates";

export default function App() {
  const [page, setPage] = useState("Overview");
  const [mobile, setMobile] = useState(false);
  const [chargerId, setChargerId] = useState(null);
  const [reservationId, setReservationId] = useState(null);
  const [revision, setRevision] = useState(0);
  const { session, saveSession, loading, error, retry } = useSession();
  const profile = session?.profile;
  const token = session?.accessToken;
  const admin = profile?.role === "ADMIN";
  const driver = profile?.role === "DRIVER";
  const refresh = useCallback(() => setRevision((value) => value + 1), []);
  const live = useLiveUpdates(token, refresh);
  const activePage =
    (page === "Station management" && !admin) ||
    (["Reservations", "Charging activity"].includes(page) && !driver)
      ? "Overview"
      : page;

  function navigate(next) {
    setPage(next);
    setMobile(false);
  }

  function accountChanged(next) {
    if (!session)
      navigate(
        next.profile.role === "ADMIN" ? "Station management" : "Find a station",
      );
    saveSession(next);
  }

  function reservationCreated(reservation) {
    setReservationId(reservation.id);
    setChargerId(null);
    refresh();
    navigate("Reservations");
  }

  return (
    <div className="min-h-screen lg:flex">
      <AppLayout
        page={activePage}
        navigate={navigate}
        mobile={mobile}
        setMobile={setMobile}
        profile={profile}
        live={live}
      >
        <div className="mx-auto max-w-[1450px] px-5 py-8 md:px-10">
          <Progress loading={loading} />
          <Problem error={error} />
          {error && (
            <div className="flex gap-2">
              {error.status !== 401 && (
                <button className="btn" onClick={retry}>
                  Retry profile
                </button>
              )}
              <button
                className="btn"
                onClick={() => {
                  saveSession(null);
                  navigate("Account");
                }}
              >
                Sign in again
              </button>
            </div>
          )}
          {activePage === "Account" && !loading && !error && (
            <Account
              key={profile?.id ?? "guest"}
              session={session}
              onSession={accountChanged}
              onSignOut={() => {
                saveSession(null);
                setReservationId(null);
                navigate("Find a station");
              }}
            />
          )}
          {activePage === "Overview" && (
            <Overview
              profile={profile}
              token={token}
              revision={revision}
              navigate={navigate}
            />
          )}
          {activePage === "Find a station" && (
            <Stations
              onReserve={setChargerId}
              canReserve={driver}
              revision={revision}
            />
          )}
          {activePage === "Reservations" && (
            <Reservations
              key={profile.id + ":" + reservationId}
              initialId={reservationId}
              token={token}
              revision={revision}
              onChange={refresh}
            />
          )}
          {activePage === "Charging activity" && (
            <Reservations
              key={"activity:" + profile.id}
              activity
              token={token}
              revision={revision}
              onChange={refresh}
            />
          )}
          {activePage === "Station management" && (
            <Management token={token} revision={revision} onChange={refresh} />
          )}
        </div>
      </AppLayout>
      {chargerId && (
        <ReservationDialog
          chargerId={chargerId}
          token={token}
          canReserve={driver}
          revision={revision}
          onClose={() => setChargerId(null)}
          onCreated={reservationCreated}
          onSignIn={() => {
            setChargerId(null);
            navigate("Account");
          }}
        />
      )}
    </div>
  );
}
