import { useState } from 'react';

import { api } from '@/api/endpoints';
import type { ApiError } from '@/api/types';
import { ErrorNotice } from '@/components/ErrorNotice';
import { Button, Field, Heading, Muted, Notice, Screen } from '@/components/ui';
import { isValidEmail } from '@/domain/validation';
import { asApiError } from '@/hooks/useAsync';

/** Új kezelő hivatkozás kérése: a válasz mindig ugyanaz, nem derül ki belőle, van-e foglalás a címhez. */
export default function ManageRequestScreen() {
  const [email, setEmail] = useState('');
  const [fieldError, setFieldError] = useState<string>();
  const [error, setError] = useState<ApiError>();
  const [sent, setSent] = useState(false);
  const [busy, setBusy] = useState(false);

  async function submit() {
    if (!isValidEmail(email)) {
      setFieldError('Adjon meg érvényes e-mail címet.');
      return;
    }
    setFieldError(undefined);
    setBusy(true);
    setError(undefined);
    try {
      await api.requestManageLinks(email);
      setSent(true);
    } catch (failure) {
      setError(asApiError(failure));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Screen>
      <Heading>Kezelő hivatkozás kérése</Heading>
      <Muted>Ha ehhez a címhez jövőbeli foglalás tartozik, elküldjük a kezeléséhez szükséges hivatkozásokat.</Muted>
      {sent ? (
        <Notice tone="success">
          Ha a megadott címhez tartozik jövőbeli foglalás, néhány percen belül levelet küldünk a hivatkozásokkal.
        </Notice>
      ) : (
        <>
          <Field
            label="E-mail cím"
            value={email}
            onChangeText={setEmail}
            error={fieldError}
            keyboardType="email-address"
            autoCapitalize="none"
            autoComplete="email"
            onSubmitEditing={submit}
          />
          {error ? <ErrorNotice error={error} onRetry={submit} /> : null}
          <Button label="Hivatkozás kérése" onPress={submit} busy={busy} />
        </>
      )}
    </Screen>
  );
}
