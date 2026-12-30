import { useCallback, useEffect, useRef, useState } from 'react';
import { ApiError } from './api';

export function explain(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 401) return 'Your session has ended. Reload the page and log in again.';
    if (error.status === 403) return 'You are not allowed to do this.';
    if (error.status === 409) return 'Too late, this has already changed.';
    if (error.status >= 500) return 'The service cannot answer now. Try again in a moment.';
  }
  return 'That did not work. Try again.';
}

/** Loads now, then again every few seconds: the services change the data behind our back, with events. */
export function usePolling<T>(load: () => Promise<T>, everyMs = 2500) {
  const [data, setData] = useState<T>();
  const [error, setError] = useState<string>();
  const latest = useRef(load);
  latest.current = load;

  const reload = useCallback(async () => {
    try {
      setData(await latest.current());
      setError(undefined);
    } catch (e) {
      setError(explain(e));
    }
  }, []);

  useEffect(() => {
    void reload();
    const timer = setInterval(() => void reload(), everyMs);
    return () => clearInterval(timer);
  }, [reload, everyMs]);

  return { data, error, reload };
}

/** Runs one action at a time and keeps its error for the page. */
export function useAction() {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string>();
  const run = async (action: () => Promise<unknown>) => {
    setBusy(true);
    setError(undefined);
    try {
      await action();
    } catch (e) {
      setError(explain(e));
    } finally {
      setBusy(false);
    }
  };
  return { busy, error, run };
}
