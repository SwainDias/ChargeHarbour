import { useState } from "react";
import { request } from "../api/client";
import { Title } from "../components/Shared";
import { Problem } from "../components/Feedback";

export default function Account({ session, onSession, onSignOut }) {
  const [register, setRegister] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [saved, setSaved] = useState(false);

  async function submit(event) {
    event.preventDefault();
    const body = Object.fromEntries(new FormData(event.currentTarget));
    setBusy(true);
    setError(null);
    setSaved(false);
    try {
      if (session) {
        const profile = await request("/auth/me", {
          method: "PATCH",
          token: session.accessToken,
          body,
        });
        onSession({ ...session, profile });
        setSaved(true);
      } else {
        onSession(
          await request(register ? "/auth/register" : "/auth/login", {
            method: "POST",
            body,
          }),
        );
      }
    } catch (failure) {
      setError(failure);
    } finally {
      setBusy(false);
    }
  }

  const title = session
    ? "Your account"
    : register
      ? "Create account"
      : "Sign in";
  return (
    <section className="max-w-md">
      <Title title={title} />
      <form onSubmit={submit} className="card bg-white p-6 mt-5 gap-4">
        <Problem error={error} />
        {(session || register) && (
          <label className="grid gap-1">
            Display name
            <input
              name="displayName"
              className="input w-full"
              defaultValue={session?.profile.displayName}
              required
              maxLength={100}
            />
          </label>
        )}
        {!session && (
          <>
            <label className="grid gap-1">
              Email
              <input
                name="email"
                type="email"
                autoComplete="email"
                className="input w-full"
                required
                maxLength={254}
              />
            </label>
            <label className="grid gap-1">
              Password
              <input
                name="password"
                type="password"
                autoComplete={register ? "new-password" : "current-password"}
                className="input w-full"
                minLength={register ? 12 : undefined}
                maxLength={72}
                required
              />
            </label>
          </>
        )}
        {session && <p>{session.profile.email}</p>}
        <button className="btn btn-primary" disabled={busy}>
          {session ? "Save profile" : title}
        </button>
        {saved && <p role="status">Profile saved.</p>}
        {session ? (
          <button type="button" className="btn btn-ghost" onClick={onSignOut}>
            Sign out
          </button>
        ) : (
          <button
            type="button"
            className="btn btn-ghost"
            onClick={() => {
              setRegister(!register);
              setError(null);
            }}
          >
            {register ? "Use an existing account" : "Create an account"}
          </button>
        )}
      </form>
    </section>
  );
}
