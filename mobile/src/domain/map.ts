import type { PublicProvider } from '@/api/types';

/** A szakember helye az OpenStreetMap-en; böngészőben vagy a telefon térképalkalmazásában nyílik meg. */
export function mapUrl(latitude: number, longitude: number): string {
  return `https://www.openstreetmap.org/?mlat=${latitude}&mlon=${longitude}#map=17/${latitude}/${longitude}`;
}

export interface MapLink {
  label: string;
  hint: string;
  url: string;
}

/**
 * A térképhivatkozás a hely pontosságától függ (spec 011): megjelölt helynél a pontot nyitja meg; ha a koordináta csak
 * a település középpontja, jelölő helyett a címre keres, hogy ne mutasson félrevezető pontot.
 */
export function providerMapLink(
  provider: Pick<PublicProvider, 'latitude' | 'longitude' | 'address' | 'locationPrecise'>,
): MapLink | null {
  const { latitude, longitude, address } = provider;
  const located = latitude !== null && longitude !== null;
  if (located && provider.locationPrecise) {
    return { label: 'Megnyitás térképen', hint: 'Az OpenStreetMap térképet nyitja meg a rendelő helyével', url: mapUrl(latitude, longitude) };
  }
  if (address) {
    return {
      label: 'Cím keresése a térképen',
      hint: 'A rendelő pontos helye nincs megjelölve; az OpenStreetMap a címre keres',
      url: `https://www.openstreetmap.org/search?query=${encodeURIComponent(address)}`,
    };
  }
  if (located) {
    return {
      label: 'Település a térképen',
      hint: 'A rendelő pontos helye nincs megjelölve; a térkép a település környékét mutatja',
      url: `https://www.openstreetmap.org/#map=13/${latitude}/${longitude}`,
    };
  }
  return null;
}
