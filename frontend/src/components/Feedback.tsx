import type { ReactNode } from "react";

export function ErrorMessage({ children }: { children: ReactNode }) {
  return children ? (
    <div className="workflow-error" role="alert">
      {children}
    </div>
  ) : null;
}

export function SuccessMessage({ children }: { children: ReactNode }) {
  return children ? (
    <div className="workflow-success" role="status">
      {children}
    </div>
  ) : null;
}

export function EmptyMessage({ children }: { children: ReactNode }) {
  return <div className="workflow-empty">{children}</div>;
}
