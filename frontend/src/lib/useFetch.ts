import { useCallback, useEffect, useRef, useState } from "react";
import { api } from "@/services/api";

export function useFetch<T>(url: string | null, initialData: T) {
  const initialValue = useRef(initialData);
  const [data, setData] = useState(initialData);
  const [loading, setLoading] = useState(Boolean(url));
  const [error, setError] = useState("");
  const [revision, setRevision] = useState(0);

  useEffect(() => {
    if (!url) {
      setData(initialValue.current);
      setLoading(false);
      return;
    }

    const controller = new AbortController();
    setLoading(true);
    setError("");
    api<T>(url, { signal: controller.signal })
      .then(setData)
      .catch((reason: unknown) => {
        if (!controller.signal.aborted) {
          setError(
            reason instanceof Error
              ? reason.message
              : "The request could not be completed.",
          );
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });

    return () => controller.abort();
  }, [revision, url]);

  const refresh = useCallback(() => setRevision((current) => current + 1), []);

  return { data, loading, error, refresh };
}
