import { useResource } from "../api/useResource";
import { Problem, Progress } from "../components/Feedback";
import { Title } from "../components/Shared";

export default function Overview({ profile, token, revision, navigate }) {
  const stations = useResource("/stations?size=1", undefined, revision);
  const reservations = useResource(
    profile?.role === "DRIVER" && "/reservations?size=1",
    token,
    revision,
  );

  return (
    <section>
      <Title
        title={profile ? "Welcome, " + profile.displayName : "ChargeHarbour"}
      />
      <Problem error={stations.error || reservations.error} />
      <Progress loading={stations.loading || reservations.loading} />
      <div className="mt-5 grid gap-4 sm:grid-cols-2">
        {stations.data && (
          <button
            className="card bg-white p-5 text-left"
            onClick={() => navigate("Find a station")}
          >
            <strong>{stations.data.totalItems} charging stations</strong>
            <span>Find a station</span>
          </button>
        )}
        {reservations.data && (
          <button
            className="card bg-white p-5 text-left"
            onClick={() => navigate("Reservations")}
          >
            <strong>{reservations.data.totalItems} reservations</strong>
            <span>View reservations</span>
          </button>
        )}
      </div>
    </section>
  );
}
