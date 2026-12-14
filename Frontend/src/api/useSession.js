import { useEffect, useState } from "react";
import { useResource } from "./useResource";

const storageKey = "chargeharbour.session";

function readSession() {
  try {
    const stored = JSON.parse(sessionStorage.getItem(storageKey));
    return stored?.accessToken && Date.parse(stored.expiresAt) > Date.now()
      ? stored
      : null;
  } catch {
    return null;
  }
}

export function useSession() {
  const [session, setSession] = useState(readSession);
  const [retry, setRetry] = useState(0);
  const profile = useResource(
    session && !session.profile ? "/auth/me" : null,
    session?.accessToken,
    retry,
  );

  function saveSession(next) {
    if (next) {
      const { accessToken, expiresAt } = next;
      sessionStorage.setItem(
        storageKey,
        JSON.stringify({ accessToken, expiresAt }),
      );
    } else sessionStorage.removeItem(storageKey);
    setSession(next);
  }

  useEffect(() => {
    if (!session) return;
    const timer = setTimeout(
      () => {
        sessionStorage.removeItem(storageKey);
        setSession(null);
      },
      Math.max(
        0,
        Math.min(2147483647, Date.parse(session.expiresAt) - Date.now()),
      ),
    );
    return () => clearTimeout(timer);
  }, [session]);

  const currentProfile = session?.profile ?? profile.data;
  return {
    session: currentProfile ? { ...session, profile: currentProfile } : null,
    loading: profile.loading,
    error: profile.error,
    retry: () => setRetry((value) => value + 1),
    saveSession,
  };
}
