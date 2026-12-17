import { fireEvent, render, screen } from '@testing-library/react-native';

import { api } from '@/api/endpoints';
import { ApiError } from '@/api/types';
import RecommendationsScreen from '@/app/(tabs)/recommendations';

import { router } from './routerMock';

jest.mock('expo-router', () => ({ router: require('./routerMock').router }));
jest.mock('@/api/endpoints', () => ({
  api: { categories: jest.fn(), nearbyProviderRecommendations: jest.fn(), settlements: jest.fn() },
}));

const mocked = api as unknown as Record<string, jest.Mock>;

describe('RecommendationsScreen', () => {
  beforeEach(() => {
    Object.values(mocked).forEach((mock) => mock.mockReset());
    mocked.categories.mockResolvedValue([{ id: 'c1', name: 'Fogászat' }]);
    mocked.settlements.mockResolvedValue([]);
    router.push.mockReset();
  });

  it('shows server field errors next to the inputs', async () => {
    mocked.nearbyProviderRecommendations.mockRejectedValue(
      new ApiError(400, 'validation', 'Érvénytelen kérés', 'Hibás adatok.', {
        categoryId: 'Válasszon egy ellátáskategóriát az ajánlások megtekintéséhez.',
        settlement: 'Adja meg a települést.',
      }),
    );
    await render(<RecommendationsScreen />);
    await screen.findByText('Fogászat');
    expect(screen.queryByText(/Most nincs megfelelő ajánlat/)).toBeNull();
    await fireEvent.press(screen.getByRole('button', { name: 'Ajánlások keresése' }));
    expect(await screen.findByText('Válasszon egy ellátáskategóriát az ajánlások megtekintéséhez.')).toBeTruthy();
    expect(screen.getByText('Adja meg a települést.')).toBeTruthy();
    expect(screen.queryByText(/Most nincs megfelelő ajánlat/)).toBeNull();
  });

  it('shows one card per provider and leads to the booking form or the provider page', async () => {
    mocked.nearbyProviderRecommendations.mockResolvedValue([
      {
        providerId: 'p1', providerName: 'Dr. Közeli', address: 'Debrecen', distanceKm: 1.2, totalSlots: 5,
        slots: [
          { slotId: 'slot-1', serviceId: 's1', serviceName: 'Kontroll', startsAt: '2099-01-15T09:00:00+01:00' },
          { slotId: 'slot-2', serviceId: 's2', serviceName: 'Szűrés', startsAt: '2099-01-15T10:00:00+01:00' },
          { slotId: 'slot-3', serviceId: 's1', serviceName: 'Kontroll', startsAt: '2099-01-15T11:00:00+01:00' },
        ],
      },
      {
        providerId: 'p2', providerName: 'Dr. Távoli', address: null, distanceKm: 40, totalSlots: 1,
        slots: [{ slotId: 'slot-9', serviceId: 's9', serviceName: 'Kontroll', startsAt: '2099-01-16T09:00:00+01:00' }],
      },
    ]);
    await render(<RecommendationsScreen />);
    await fireEvent.press(await screen.findByText('Fogászat'));
    await fireEvent.changeText(screen.getByLabelText('Kiinduló település'), '4024 Debrecen');
    await fireEvent.press(screen.getByRole('button', { name: 'Ajánlások keresése' }));
    expect(await screen.findByText('Dr. Közeli')).toBeTruthy();
    expect(screen.getByText('Dr. Távoli')).toBeTruthy();
    expect(screen.getByText('Távolság: 1,2 km')).toBeTruthy();
    expect(mocked.nearbyProviderRecommendations).toHaveBeenCalledWith({
      categoryId: 'c1', settlement: '4024 Debrecen', from: undefined, to: undefined,
    });
    // Az első rendelőnek több időpontja van, mint ami látszik; a másodiknak nincs több.
    expect(screen.getAllByText(/^Összes időpont/)).toHaveLength(1);
    expect(screen.getByText('Összes időpont (5)')).toBeTruthy();
    expect(screen.getAllByRole('button', { name: /foglalása$/ })).toHaveLength(4);

    await fireEvent.press(screen.getByRole('button', { name: /Szűrés foglalása$/ }));
    expect(router.push).toHaveBeenLastCalledWith({
      pathname: '/book',
      params: { providerId: 'p1', serviceId: 's2', slotId: 'slot-2' },
    });
    await fireEvent.press(screen.getByText('Dr. Távoli'));
    expect(router.push).toHaveBeenLastCalledWith({ pathname: '/providers/[id]', params: { id: 'p2' } });
  });
});
