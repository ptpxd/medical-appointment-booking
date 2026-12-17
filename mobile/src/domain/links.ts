/** A levelekben kapott hivatkozások fajtái; az alkalmazás útvonalai megegyeznek a weboldal útjaival. */
export type AppLinkKind = 'booking-confirm' | 'booking-manage' | 'review-confirm';

export interface AppLink {
  kind: AppLinkKind;
  id: string;
  token: string;
}

const ROUTES: { suffix: string; kind: AppLinkKind; route: string }[] = [
  { suffix: '/bookings/confirm', kind: 'booking-confirm', route: '/bookings/confirm' },
  { suffix: '/bookings/manage', kind: 'booking-manage', route: '/bookings/manage' },
  { suffix: '/reviews/confirm', kind: 'review-confirm', route: '/reviews/confirm' },
];

const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const TOKEN_PATTERN = /^[A-Za-z0-9_-]+$/;

/**
 * Bármilyen gazdanevű vagy sémájú (https://…, http://localhost:8081/…, idopontfoglalo://…) hivatkozást elfogad,
 * ha az útvonala a fenti háromból való, és érvényes `id` és `token` paramétere van. Egyébként `null`.
 */
export function parseAppLink(text: string): AppLink | null {
  const trimmed = text.trim();
  const queryStart = trimmed.indexOf('?');
  if (queryStart < 0) return null;
  const withoutQuery = trimmed.slice(0, queryStart).replace(/\/+$/, '');
  // `idopontfoglalo://bookings/manage` esetén a „bookings” a gazdanév helyén áll, ezért az útvonal elejére tesszük.
  const path = withoutQuery.replace(/^[a-z][a-z0-9+.-]*:\/\/(?=bookings\/|reviews\/)/i, '/');
  const route = ROUTES.find((candidate) => path === candidate.suffix || path.endsWith(candidate.suffix));
  if (!route) return null;
  const params = new Map<string, string>();
  for (const pair of trimmed.slice(queryStart + 1).split('#')[0].split('&')) {
    const [key, value = ''] = pair.split('=');
    try {
      params.set(decodeURIComponent(key), decodeURIComponent(value));
    } catch {
      return null;
    }
  }
  const id = params.get('id') ?? '';
  const token = params.get('token') ?? '';
  if (!UUID_PATTERN.test(id) || !TOKEN_PATTERN.test(token)) return null;
  return { kind: route.kind, id, token };
}

/** Az alkalmazáson belüli útvonal egy hivatkozáshoz (expo-router `href`). */
export function routeFor(link: AppLink): { pathname: string; params: { id: string; token: string } } {
  const route = ROUTES.find((candidate) => candidate.kind === link.kind)!;
  return { pathname: route.route, params: { id: link.id, token: link.token } };
}
