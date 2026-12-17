import { fireEvent, render, screen } from '@testing-library/react-native';

import { api } from '@/api/endpoints';
import { ApiError } from '@/api/types';
import RecommendationsScreen from '@/app/(tabs)/recommendations';

import { router } from './routerMock';

jest.mock('expo-router', () => ({ router: require('./routerMock').router }));
jest.mock('@/api/endpoints', () => ({
  api: { categories: jest.fn(), nearbyRecommendations: jest.fn(), settlements: jest.fn() },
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
    mocked.nearbyRecommendations.mockRejectedValue(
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

  it('lists recommendations and leads to the booking form', async () => {
    mocked.nearbyRecommendations.mockResolvedValue([
      {
        providerId: 'p1', providerName: 'Dr. Közeli', address: 'Debrecen', serviceId: 's1', serviceName: 'Kontroll',
        slotId: 'slot-1', startsAt: '2099-01-15T09:00:00+01:00', distanceKm: 1.2,
      },
    ]);
    await render(<RecommendationsScreen />);
    await fireEvent.press(await screen.findByText('Fogászat'));
    await fireEvent.changeText(screen.getByLabelText('Kiinduló település'), '4024 Debrecen');
    await fireEvent.press(screen.getByRole('button', { name: 'Ajánlások keresése' }));
    expect(await screen.findByText('Dr. Közeli')).toBeTruthy();
    expect(screen.getByText('1,2 km')).toBeTruthy();
    expect(mocked.nearbyRecommendations).toHaveBeenCalledWith({
      categoryId: 'c1', settlement: '4024 Debrecen', from: undefined, to: undefined,
    });
    await fireEvent.press(screen.getByText('Dr. Közeli'));
    expect(router.push).toHaveBeenCalledWith({
      pathname: '/book',
      params: { providerId: 'p1', serviceId: 's1', slotId: 'slot-1' },
    });
  });
});
