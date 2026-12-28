import { api } from "@/services/api";
import type { LibraryItem, PageResponse } from "@/types";
import type { LibraryItemPayload } from "@/types/requests";

export function listCategories(
  departmentId: string | number,
  params: URLSearchParams,
) {
  return api<PageResponse<LibraryItem>>(
    `/departments/${departmentId}/categories?${params}`,
  );
}

export function listCategoryKpis(categoryId: number, params: URLSearchParams) {
  return api<PageResponse<LibraryItem>>(
    `/categories/${categoryId}/kpis?${params}`,
  );
}

export function saveCategory(
  departmentId: string | number,
  id: number | null,
  request: LibraryItemPayload,
) {
  return api<LibraryItem>(
    id ? `/categories/${id}` : `/departments/${departmentId}/categories`,
    {
      method: id ? "PUT" : "POST",
      body: JSON.stringify(request),
    },
  );
}

export function saveKpi(
  categoryId: number | null,
  id: number | null,
  request: LibraryItemPayload,
) {
  return api<LibraryItem>(
    id ? `/kpis/${id}` : `/categories/${categoryId}/kpis`,
    {
      method: id ? "PUT" : "POST",
      body: JSON.stringify(request),
    },
  );
}

export function setLibraryItemActive(
  kind: "category" | "kpi",
  id: number,
  active: boolean,
) {
  const resource = kind === "category" ? "categories" : "kpis";
  return api<void>(`/${resource}/${id}${active ? "" : "/reactivate"}`, {
    method: active ? "DELETE" : "PATCH",
  });
}
