import { api } from "@/services/api";
import type { NotificationMessage, PageResponse } from "@/types";

export function listNotifications(params: URLSearchParams) {
  return api<PageResponse<NotificationMessage>>(`/notifications?${params}`);
}

export function markNotificationRead(id: number) {
  return api<void>(`/notifications/${id}/read`, { method: "POST" });
}
