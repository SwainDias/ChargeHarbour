export function Problem({ error }) {
  return (
    error && (
      <div role="alert" className="alert alert-error my-3">
        {error.message}
      </div>
    )
  );
}

export function Progress({ loading }) {
  return (
    loading && (
      <p role="status" className="my-3 text-sm">
        Loading…
      </p>
    )
  );
}

export function Pagination({ result, onPage }) {
  if (!result || result.totalPages < 2) return null;
  return (
    <div className="join mt-4">
      <button
        className="btn join-item"
        disabled={result.page === 0}
        onClick={() => onPage(result.page - 1)}
      >
        Previous
      </button>
      <span className="btn join-item pointer-events-none">
        {result.page + 1} / {result.totalPages}
      </span>
      <button
        className="btn join-item"
        disabled={result.page + 1 >= result.totalPages}
        onClick={() => onPage(result.page + 1)}
      >
        Next
      </button>
    </div>
  );
}
