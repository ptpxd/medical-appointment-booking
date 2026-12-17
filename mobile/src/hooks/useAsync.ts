import { useCallback, useEffect, useState } from 'react';

import { ApiError } from '@/api/types';

export interface AsyncState<T> {
  data: T | undefined;
  error: ApiError | undefined;
  loading: boolean;
  reload: () => void;
}

function asApiError(error: unknown): ApiError {
  return error instanceof ApiError
    ? error
    : new ApiError(0, 'internal', 'Hiba', 'Váratlan hiba történt. Kérjük, próbálja újra később.');
}

/**
 * Betölt egy adatot, amikor a függőségek változnak; a `reload` újrapróbálja. Egy elavult (közben lecserélt) kérés
 * eredményét eldobja, hogy ne írja felül a frissebbet. `enabled: false` esetén nem tölt.
 *
 * A `loading` a renderben számolódik (a legutóbbi eredmény kulcsa eltér-e a mostanitól), így az effect csak a kérés
 * visszatérésekor állít állapotot. A függőségek egyszerű értékek (azonosítók), ezekből készül a kulcs.
 */
export function useAsync<T>(load: () => Promise<T>, deps: unknown[], enabled = true): AsyncState<T> {
  const [attempt, setAttempt] = useState(0);
  const [result, setResult] = useState<{ key?: string; data?: T; error?: ApiError }>({});
  const key = JSON.stringify([...deps, attempt]);

  useEffect(() => {
    if (!enabled) return;
    let active = true;
    load().then(
      (data) => {
        if (active) setResult({ key, data });
      },
      (failure: unknown) => {
        if (active) setResult((previous) => ({ key, data: previous.data, error: asApiError(failure) }));
      },
    );
    return () => {
      active = false;
    };
    // A betöltőt a hívó által megadott függőségek (a kulcs) határozzák meg.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key, enabled]);

  const reload = useCallback(() => setAttempt((value) => value + 1), []);
  const current = result.key === key;
  return {
    data: result.data,
    error: current ? result.error : undefined,
    loading: enabled && !current,
    reload,
  };
}

export { asApiError };
