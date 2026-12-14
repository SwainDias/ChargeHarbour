export class ApiError extends Error {
  constructor(status, problem) {
    super(
      problem?.errors
        ?.map(({ field, message }) => field + ": " + message)
        .join(", ") ||
        problem?.detail ||
        "Request failed (" + status + ")",
    );
    this.status = status;
    this.code = problem?.code;
  }
}

export function query(path, params) {
  const entries = Object.entries(params).filter(
    ([, value]) => value !== "" && value != null,
  );
  return entries.length ? path + "?" + new URLSearchParams(entries) : path;
}

export async function request(
  path,
  { token, body, method = "GET", key, signal } = {},
) {
  const headers = { Accept: "application/json, application/problem+json" };
  if (token) headers.Authorization = "Bearer " + token;
  if (body !== undefined) headers["Content-Type"] = "application/json";
  if (key) headers["Idempotency-Key"] = key;
  let response;
  try {
    response = await fetch("/api/v1" + path, {
      method,
      headers,
      body: JSON.stringify(body),
      signal,
    });
  } catch (error) {
    if (error.name === "AbortError") throw error;
    throw new Error("Could not reach ChargeHarbour. Try again.");
  }
  const data = await response.json().catch(() => null);
  if (!response.ok) throw new ApiError(response.status, data);
  return data;
}
