export type SortField<T> = Record<
  string,
  (item: T) => string | number | null | undefined
>;

export function sortRows<T>(
  rows: readonly T[],
  sort: string,
  fields: SortField<T>,
  fallback: string,
): T[] {
  const [requestedField, requestedDirection] = sort.split(":");
  const field = fields[requestedField] ? requestedField : fallback;
  const direction = requestedDirection === "desc" ? -1 : 1;
  const select = fields[field];
  return [...rows].sort((left, right) => {
    const leftValue = select(left);
    const rightValue = select(right);
    const result =
      typeof leftValue === "number" && typeof rightValue === "number"
        ? leftValue - rightValue
        : String(leftValue ?? "").localeCompare(
            String(rightValue ?? ""),
            undefined,
            { numeric: true, sensitivity: "base" },
          );
    return result * direction;
  });
}

export function toggleSort(
  setSort: (value: string | ((currentValue: string) => string)) => void,
  field: string,
) {
  setSort((current) => {
    const [activeField, direction] = current.split(":");
    return `${field}:${activeField === field && direction === "asc" ? "desc" : "asc"}`;
  });
}
