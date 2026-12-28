import { useCallback, useEffect, useState } from "react";
import {
  listNotifications,
  markNotificationRead,
} from "@/services/notificationService";
import {
  useQueryPage,
  useQueryParam,
  useUpdateQueryParams,
} from "@/lib/useQueryParam";
import { EmptyMessage, ErrorMessage } from "@/components/Feedback";
import { PageControls } from "@/components/PageControls";
import type { NotificationMessage } from "@/types";
import { messageOf } from "@/pages/shared/workflowShared";

export function NotificationsPage() {
  const [notifications, setNotifications] = useState<NotificationMessage[]>([]);
  const [query, setQuery] = useState("");
  const [search] = useQueryParam("notificationQ");
  const [unreadValue] = useQueryParam("notificationUnread");
  const unreadOnly = unreadValue === "true";
  const [page, setPage] = useQueryPage("notificationPage");
  const updateQueryParams = useUpdateQueryParams();
  const [total, setTotal] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [busyId, setBusyId] = useState<number | null>(null);
  const pageSize = 20;

  useEffect(() => {
    setQuery(search);
  }, [search]);

  const load = useCallback(async () => {
    setLoading(true);
    setError("");
    try {
      const params = new URLSearchParams({
        q: search,
        unreadOnly: String(unreadOnly),
        page: String(page),
        size: String(pageSize),
      });
      const result = await listNotifications(params);
      setNotifications(result.items);
      setTotal(result.total);
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setLoading(false);
    }
  }, [page, search, unreadOnly]);
  useEffect(() => {
    void load();
  }, [load]);

  async function markRead(id: number) {
    setBusyId(id);
    setError("");
    try {
      await markNotificationRead(id);
      setNotifications((current) =>
        current.map((notification) =>
          notification.id === id
            ? { ...notification, read: true }
            : notification,
        ),
      );
      if (unreadOnly) await load();
    } catch (reason) {
      setError(messageOf(reason));
    } finally {
      setBusyId(null);
    }
  }

  return (
    <div className="workflow-stack">
      <ErrorMessage>{error}</ErrorMessage>
      <section className="surface workflow-panel">
        <div className="workflow-panel-heading">
          <div>
            <h2>Recent notifications</h2>
            <p>Your recent performance updates and reminders.</p>
          </div>
          <button
            type="button"
            className={`secondary-button compact-button${loading ? " is-loading" : ""}`}
            onClick={() => void load()}
            disabled={loading}
          >
            Refresh
          </button>
        </div>
        <div className="inline-actions">
          <input
            className="search-input"
            aria-label="Search notifications"
            placeholder="Search notifications"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            onKeyDown={(event) => {
              if (event.key === "Enter") {
                event.preventDefault();
                updateQueryParams({
                  notificationQ: query.trim(),
                  notificationPage: null,
                });
              }
            }}
          />
          <button
            type="button"
            className={`secondary-button compact-button${loading ? " is-loading" : ""}`}
            disabled={loading}
            onClick={() => {
              updateQueryParams({
                notificationQ: query.trim(),
                notificationPage: null,
              });
              if (page === 0) void load();
            }}
          >
            Search
          </button>
          <label className="check-label">
            <input
              type="checkbox"
              checked={unreadOnly}
              onChange={(event) =>
                updateQueryParams({
                  notificationUnread: event.target.checked ? "true" : null,
                  notificationPage: null,
                })
              }
            />
            <span>Unread only</span>
          </label>
        </div>
        {loading ? (
          <EmptyMessage>Loading notifications…</EmptyMessage>
        ) : notifications.length === 0 ? (
          <EmptyMessage>
            {search.trim()
              ? "No notifications match this search."
              : unreadOnly
                ? "There are no unread notifications."
                : "No notifications yet."}
          </EmptyMessage>
        ) : (
          <div className="notification-list">
            {notifications.map((notification) => (
              <article
                key={notification.id}
                className={`notification-item ${notification.read ? "" : "unread"}`}
              >
                <div className="notification-mark" aria-hidden="true" />
                <div className="notification-copy">
                  <strong>{notification.subject}</strong>
                  <p>{notification.message}</p>
                  <span
                    className={`status-pill ${notification.read ? "status-neutral" : "status-progress"}`}
                  >
                    {notification.read ? "Read" : "New"}
                  </span>
                </div>
                {!notification.read && (
                  <button
                    className={`text-button${busyId === notification.id ? " is-loading" : ""}`}
                    type="button"
                    disabled={busyId === notification.id}
                    onClick={() => void markRead(notification.id)}
                  >
                    {busyId === notification.id ? "Saving…" : "Mark read"}
                  </button>
                )}
              </article>
            ))}
          </div>
        )}
        {!loading && notifications.length > 0 && (
          <PageControls
            page={page}
            size={pageSize}
            total={total}
            onPage={setPage}
            loading={loading}
          />
        )}
      </section>
    </div>
  );
}
