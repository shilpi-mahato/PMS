import { useCallback, useEffect, useRef } from "react";
import { useSearchParams } from "react-router-dom";

type QueryParamUpdate =
  string | null | ((currentValue: string | null) => string | null);

export function useUpdateQueryParams() {
  const [searchParams, setSearchParams] = useSearchParams();
  const currentParams = useRef(new URLSearchParams(searchParams));
  const setSearchParamsRef = useRef(setSearchParams);
  setSearchParamsRef.current = setSearchParams;

  useEffect(() => {
    currentParams.current = new URLSearchParams(searchParams);
  }, [searchParams]);

  return useCallback((updates: Record<string, QueryParamUpdate>) => {
    const nextParams = new URLSearchParams(currentParams.current);
    for (const [key, value] of Object.entries(updates)) {
      const currentValue = nextParams.get(key);
      const resolvedValue =
        typeof value === "function" ? value(currentValue) : value;
      if (resolvedValue === null || resolvedValue === "")
        nextParams.delete(key);
      else nextParams.set(key, resolvedValue);
    }
    currentParams.current = nextParams;
    setSearchParamsRef.current(nextParams, { replace: true });
  }, []);
}

export function useQueryParam(key: string, defaultValue = "") {
  const [searchParams, setSearchParams] = useSearchParams();
  const currentParams = useRef(new URLSearchParams(searchParams));

  useEffect(() => {
    currentParams.current = new URLSearchParams(searchParams);
  }, [searchParams]);

  const value = searchParams.get(key) ?? defaultValue;
  const setValue = useCallback(
    (nextValue: string | ((currentValue: string) => string)) => {
      const nextParams = new URLSearchParams(currentParams.current);
      const currentValue = nextParams.get(key) ?? defaultValue;
      const resolvedValue =
        typeof nextValue === "function" ? nextValue(currentValue) : nextValue;
      if (resolvedValue === defaultValue) nextParams.delete(key);
      else nextParams.set(key, resolvedValue);
      currentParams.current = nextParams;
      setSearchParams(nextParams, { replace: true });
    },
    [defaultValue, key, setSearchParams],
  );

  return [value, setValue] as const;
}

export function useQueryPage(key = "page") {
  const [value, setValue] = useQueryParam(key, "0");
  const page = Number.parseInt(value, 10);
  const safePage = Number.isInteger(page) && page >= 0 ? page : 0;
  const setPage = useCallback(
    (nextPage: number | ((currentPage: number) => number)) => {
      setValue((currentValue) => {
        const currentParsed = Number.parseInt(currentValue, 10);
        const currentPage =
          Number.isInteger(currentParsed) && currentParsed >= 0
            ? currentParsed
            : 0;
        const resolvedPage =
          typeof nextPage === "function" ? nextPage(currentPage) : nextPage;
        return String(Math.max(0, resolvedPage));
      });
    },
    [setValue],
  );

  return [safePage, setPage] as const;
}

export function useQueryNumber(key: string) {
  const [value, setValue] = useQueryParam(key);
  const parsed = Number.parseInt(value, 10);
  const numberValue =
    Number.isSafeInteger(parsed) && parsed > 0 ? parsed : null;
  const setNumberValue = useCallback(
    (
      nextValue:
        number | null | ((currentValue: number | null) => number | null),
    ) => {
      setValue((current) => {
        const currentParsed = Number.parseInt(current, 10);
        const currentNumber =
          Number.isSafeInteger(currentParsed) && currentParsed > 0
            ? currentParsed
            : null;
        const resolved =
          typeof nextValue === "function"
            ? nextValue(currentNumber)
            : nextValue;
        return resolved === null ? "" : String(resolved);
      });
    },
    [setValue],
  );

  return [numberValue, setNumberValue] as const;
}
