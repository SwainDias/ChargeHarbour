import { useEffect, useState } from "react";
import { request } from "./client";

export function useResource(path, token, revision = 0) {
  const [result, setResult] = useState(null);

  useEffect(() => {
    if (!path) return;
    const controller = new AbortController();
    request(path, { token, signal: controller.signal }).then(
      (data) => {
        if (!controller.signal.aborted)
          setResult({ path, token, revision, data });
      },
      (error) => {
        if (!controller.signal.aborted)
          setResult({ path, token, revision, error });
      },
    );
    return () => controller.abort();
  }, [path, token, revision]);

  if (!path) return {};
  if (!result || result.path !== path || result.token !== token)
    return { loading: true };
  return { ...result, loading: result.revision !== revision };
}
