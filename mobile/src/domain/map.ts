/** A szakember helye az OpenStreetMap-en; böngészőben vagy a telefon térképalkalmazásában nyílik meg. */
export function mapUrl(latitude: number, longitude: number): string {
  return `https://www.openstreetmap.org/?mlat=${latitude}&mlon=${longitude}#map=17/${latitude}/${longitude}`;
}
