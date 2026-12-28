export function SortHeader({
  field,
  label,
  sort,
  onSort,
}: {
  field: string;
  label: string;
  sort: string;
  onSort: (field: string) => void;
}) {
  const [activeField, direction] = sort.split(":");
  const active = activeField === field;
  return (
    <th
      aria-sort={
        active ? (direction === "desc" ? "descending" : "ascending") : "none"
      }
    >
      <button
        type="button"
        className="sort-header"
        onClick={() => onSort(field)}
      >
        {label}
        <span aria-hidden="true">
          {active ? (direction === "desc" ? " ↓" : " ↑") : " ↕"}
        </span>
      </button>
    </th>
  );
}
