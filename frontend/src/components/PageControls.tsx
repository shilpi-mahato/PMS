export function PageControls({
  page,
  size,
  total,
  onPage,
  loading = false,
}: {
  page: number;
  size: number;
  total: number;
  onPage: (page: number) => void;
  loading?: boolean;
}) {
  const pageCount = Math.ceil(total / size);
  if (pageCount <= 1) return null;

  return (
    <div className="list-pagination">
      <span>
        {total} items · Page {page + 1} of {pageCount}
      </span>
      <div className="inline-actions">
        <button
          type="button"
          className={`secondary-button compact-button${loading ? " is-loading" : ""}`}
          disabled={loading || page === 0}
          onClick={() => onPage(page - 1)}
        >
          Previous
        </button>
        <button
          type="button"
          className={`secondary-button compact-button${loading ? " is-loading" : ""}`}
          disabled={loading || page + 1 >= pageCount}
          onClick={() => onPage(page + 1)}
        >
          Next
        </button>
      </div>
    </div>
  );
}
