import { render, screen } from '@testing-library/react-native';

import { api } from '@/api/endpoints';
import type { PublicProvider } from '@/api/types';
import ProviderScreen from '@/app/providers/[id]';

jest.mock('expo-router', () => {
  const mock = require('./routerMock');
  return { router: mock.router, useLocalSearchParams: () => mock.params.current };
});
jest.mock('@/api/endpoints', () => ({
  api: { provider: jest.fn(), availability: jest.fn(), reviews: jest.fn() },
}));

const { params } = jest.requireMock('./routerMock') as typeof import('./routerMock');
const mocked = api as jest.Mocked<typeof api>;

function provider(bookingEnabled: boolean): PublicProvider {
  return {
    id: 'p1', name: 'Dr. Teszt', description: null, publicContact: null, address: 'Debrecen', latitude: null,
    longitude: null, rating: null, photos: [], bookingEnabled, locationPrecise: false,
    services: [{ id: 's1', name: 'Kontroll', durationMinutes: 30, categoryId: null, categoryName: null }],
  };
}

describe('ProviderScreen', () => {
  beforeEach(() => {
    params.current = { id: 'p1' };
    mocked.availability.mockResolvedValue([
      {
        id: 'slot-1', serviceId: 's1', localStartsAt: '2099-01-15T09:00:00+01:00', localEndsAt: '2099-01-15T09:30:00+01:00',
      },
    ]);
    mocked.reviews.mockResolvedValue({ average: null, total: 0, reviews: [] });
  });

  it('offers bookable slots and the review button when online booking is on', async () => {
    mocked.provider.mockResolvedValue(provider(true));
    await render(<ProviderScreen />);
    expect(await screen.findByRole('button', { name: /09:00$/ })).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Vélemény írása' })).toBeTruthy();
    expect(screen.queryByText(/online foglalás jelenleg nem érhető el/)).toBeNull();
  });

  it('shows slots only as information when online booking is off', async () => {
    mocked.provider.mockResolvedValue(provider(false));
    await render(<ProviderScreen />);
    expect(await screen.findByText(/online foglalás jelenleg nem érhető el/)).toBeTruthy();
    expect(await screen.findByText('09:00–10:00')).toBeTruthy();
    expect(screen.getByText('09:00')).toBeTruthy();
    expect(screen.queryByRole('button', { name: /09:00$/ })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Vélemény írása' })).toBeNull();
  });
});
