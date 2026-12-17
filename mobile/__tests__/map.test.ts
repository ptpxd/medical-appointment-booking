import { providerMapLink } from '@/domain/map';

describe('providerMapLink', () => {
  it('opens the pinned point when the location is precise', () => {
    const link = providerMapLink({ latitude: 47.5289, longitude: 21.6254, address: '4024 Debrecen, Kossuth utca 49.', locationPrecise: true });
    expect(link?.label).toBe('Megnyitás térképen');
    expect(link?.url).toBe('https://www.openstreetmap.org/?mlat=47.5289&mlon=21.6254#map=17/47.5289/21.6254');
  });

  it('searches for the address instead of showing the settlement centre as a pin', () => {
    const link = providerMapLink({ latitude: 47.5333, longitude: 21.6333, address: '4024 Debrecen, Kossuth utca 49.', locationPrecise: false });
    expect(link?.label).toBe('Cím keresése a térképen');
    expect(link?.url).toBe('https://www.openstreetmap.org/search?query=4024%20Debrecen%2C%20Kossuth%20utca%2049.');
    expect(link?.url).not.toContain('mlat');
  });

  it('falls back to the settlement area, and to nothing without any location', () => {
    expect(providerMapLink({ latitude: 47.5, longitude: 21.6, address: null, locationPrecise: false })?.label).toBe('Település a térképen');
    expect(providerMapLink({ latitude: null, longitude: null, address: null, locationPrecise: false })).toBeNull();
  });
});
