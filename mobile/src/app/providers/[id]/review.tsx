import { useLocalSearchParams } from 'expo-router';
import { useState } from 'react';

import { api } from '@/api/endpoints';
import type { ApiError } from '@/api/types';
import { ErrorNotice } from '@/components/ErrorNotice';
import { RatingInput } from '@/components/RatingStars';
import { Button, Field, Heading, Muted, Notice, Screen } from '@/components/ui';
import { type FieldErrors, hasErrors, validateReview } from '@/domain/validation';
import { asApiError } from '@/hooks/useAsync';

/**
 * Vélemény írása. A válasz mindig ugyanaz a semleges üzenet: nem derül ki, hogy az e-mail címhez tartozik-e lezajlott
 * foglalás; a megerősítő levél csak jogosult címre megy.
 */
export default function WriteReviewScreen() {
  const { id = '' } = useLocalSearchParams<{ id?: string }>();
  const [nickname, setNickname] = useState('');
  const [rating, setRating] = useState(0);
  const [body, setBody] = useState('');
  const [email, setEmail] = useState('');
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});
  const [error, setError] = useState<ApiError>();
  const [sent, setSent] = useState(false);
  const [busy, setBusy] = useState(false);

  async function submit() {
    const local = validateReview({ nickname, rating, body, email });
    setFieldErrors(local);
    if (hasErrors(local)) return;
    setBusy(true);
    setError(undefined);
    try {
      await api.submitReview(id, { nickname: nickname.trim(), rating, body: body.trim(), email: email.trim() });
      setSent(true);
    } catch (failure) {
      const apiError = asApiError(failure);
      setFieldErrors(apiError.fieldErrors);
      if (apiError.type !== 'validation' || !hasErrors(apiError.fieldErrors)) setError(apiError);
    } finally {
      setBusy(false);
    }
  }

  if (sent) {
    return (
      <Screen>
        <Heading>Köszönjük!</Heading>
        <Notice tone="success">
          Ha az e-mail címhez lezajlott foglalás tartozik ennél a szakembernél, megerősítő levelet küldünk. A vélemény a
          levélben lévő hivatkozással történő megerősítés után, csak a becenévvel jelenik meg.
        </Notice>
      </Screen>
    );
  }

  return (
    <Screen>
      <Heading>Vélemény írása</Heading>
      <Muted>Véleményt az írhat, akinek ennél a szakembernél már lezajlott, megerősített foglalása volt.</Muted>
      <Field label="Becenév" value={nickname} onChangeText={setNickname} error={fieldErrors.nickname} maxLength={40} />
      <RatingInput value={rating} onChange={setRating} error={fieldErrors.rating} />
      <Field
        label="Vélemény"
        value={body}
        onChangeText={setBody}
        error={fieldErrors.body}
        multiline
        maxLength={2000}
      />
      <Field
        label="E-mail cím (nem jelenik meg)"
        value={email}
        onChangeText={setEmail}
        error={fieldErrors.email}
        keyboardType="email-address"
        autoCapitalize="none"
        autoComplete="email"
      />
      {error ? <ErrorNotice error={error} onRetry={submit} /> : null}
      <Button label="Vélemény beküldése" onPress={submit} busy={busy} />
    </Screen>
  );
}
