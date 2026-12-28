import { useCallback, useEffect, useId, useRef, useState } from "react";
import { createPortal } from "react-dom";

export type DialogTone = "success" | "error" | "warning" | "confirmation";

export interface DialogOptions {
  title: string;
  message: string;
  tone?: DialogTone;
  confirmText?: string;
  cancelText?: string;
}

interface DialogRequest extends DialogOptions {
  id: number;
  kind: "message" | "confirmation";
  tone: DialogTone;
}

interface PendingDialog {
  request: DialogRequest;
  resolve: (accepted: boolean) => void;
}

export function useAppDialog() {
  const [dialog, setDialog] = useState<DialogRequest | null>(null);
  const active = useRef<PendingDialog | null>(null);
  const queued = useRef<PendingDialog[]>([]);
  const nextId = useRef(0);

  const enqueue = useCallback(
    (options: DialogOptions, kind: DialogRequest["kind"]) =>
      new Promise<boolean>((resolve) => {
        const request: DialogRequest = {
          ...options,
          id: ++nextId.current,
          kind,
          tone:
            options.tone ??
            (kind === "confirmation" ? "confirmation" : "success"),
        };
        const pending = { request, resolve };
        if (active.current) {
          queued.current.push(pending);
        } else {
          active.current = pending;
          setDialog(request);
        }
      }),
    [],
  );

  const confirm = useCallback(
    (options: DialogOptions) =>
      enqueue(
        { ...options, tone: options.tone ?? "confirmation" },
        "confirmation",
      ),
    [enqueue],
  );

  const showMessage = useCallback(
    (options: DialogOptions) =>
      enqueue({ ...options, tone: options.tone ?? "success" }, "message").then(
        () => undefined,
      ),
    [enqueue],
  );

  const resolveDialog = useCallback((accepted: boolean) => {
    const current = active.current;
    if (!current) return;

    current.resolve(current.request.kind === "message" || accepted);
    const next = queued.current.shift() ?? null;
    active.current = next;
    setDialog(next?.request ?? null);
  }, []);

  return { dialog, confirm, showMessage, resolveDialog };
}

export function AppDialog({
  dialog,
  onResolve,
}: {
  dialog: DialogRequest | null;
  onResolve: (accepted: boolean) => void;
}) {
  const panel = useRef<HTMLElement>(null);
  const titleId = useId();
  const messageId = useId();

  useEffect(() => {
    if (!dialog) return;
    const previousFocus =
      document.activeElement instanceof HTMLElement
        ? document.activeElement
        : null;
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    panel.current
      ?.querySelector<HTMLButtonElement>("[data-app-dialog-primary]")
      ?.focus();
    return () => {
      document.body.style.overflow = previousOverflow;
      previousFocus?.focus();
    };
  }, [dialog?.id]);

  if (!dialog) return null;

  const dismiss = () => onResolve(dialog.kind === "message");
  const symbol =
    dialog.tone === "success"
      ? "✓"
      : dialog.tone === "confirmation"
        ? "?"
        : "!";

  return createPortal(
    <div
      className="app-dialog-backdrop"
      onClick={(event) => {
        if (event.target === event.currentTarget) dismiss();
      }}
    >
      <section
        ref={panel}
        className={`app-dialog app-dialog-${dialog.tone}`}
        role={
          dialog.kind === "confirmation" || dialog.tone === "error"
            ? "alertdialog"
            : "dialog"
        }
        aria-modal="true"
        aria-labelledby={titleId}
        aria-describedby={messageId}
        tabIndex={-1}
        onKeyDown={(event) => {
          if (event.key === "Escape") {
            event.preventDefault();
            dismiss();
            return;
          }
          if (event.key !== "Tab") return;
          const buttons = panel.current?.querySelectorAll<HTMLButtonElement>(
            "button:not(:disabled)",
          );
          if (!buttons?.length) return;
          const first = buttons[0];
          const last = buttons[buttons.length - 1];
          const focusIsInside = panel.current?.contains(document.activeElement);
          if (
            event.shiftKey &&
            (document.activeElement === first || !focusIsInside)
          ) {
            event.preventDefault();
            last.focus();
          } else if (
            !event.shiftKey &&
            (document.activeElement === last || !focusIsInside)
          ) {
            event.preventDefault();
            first.focus();
          }
        }}
      >
        <div className="app-dialog-heading">
          <span className="app-dialog-symbol" aria-hidden="true">
            {symbol}
          </span>
          <h2 id={titleId}>{dialog.title}</h2>
        </div>
        <p id={messageId} className="app-dialog-message">
          {dialog.message}
        </p>
        <div
          className={`app-dialog-actions ${dialog.kind === "message" ? "app-dialog-actions-message" : ""}`}
        >
          {dialog.kind === "confirmation" && (
            <button
              className="app-dialog-button app-dialog-cancel"
              type="button"
              onClick={() => onResolve(false)}
            >
              {dialog.cancelText ?? "Cancel"}
            </button>
          )}
          <button
            className={`app-dialog-button app-dialog-primary app-dialog-primary-${dialog.tone}`}
            type="button"
            data-app-dialog-primary
            onClick={() => onResolve(true)}
          >
            {dialog.confirmText ??
              (dialog.kind === "confirmation" ? "Confirm" : "OK")}
          </button>
        </div>
      </section>
    </div>,
    document.body,
  );
}
