import { fireEvent, render, screen } from '@testing-library/react-native';
import { Linking } from 'react-native';

import { api } from '@/api/endpoints';
import SearchScreen from '@/app/(tabs)/index';

import { router } from './routerMock';

jest.mock('expo-router', () => ({ router: require('./routerMock').router }));
jest.mock('@/api/endpoints', () => ({ api: { categories: jest.fn(), searchProviders: jest.fn() } }));

const categories = api.categories as jest.Mock;
const searchProviders = api.searchProviders as jest.Mock;

describe('SearchScreen', () => {
  beforeEach(() => {
    categories.mockResolvedValue([{ id: 'c1', name: 'Fogászat' }]);
    searchProviders.mockReset();
    router.push.mockReset();
  });

  it('says "no results" only after an actual search', async () => {
    searchProviders.mockResolvedValue([]);
    await render(<SearchScreen />);
    expect(await screen.findByText('Fogászat')).toBeTruthy();
    expect(screen.queryByText(/Nincs találat/)).toBeNull();

    await fireEvent.changeText(screen.getByLabelText('Keresett kifejezés'), 'nemlétező');
    await fireEvent.press(screen.getByText('Fogászat'));
    await fireEvent.press(screen.getByRole('button', { name: 'Keresés' }));
    expect(await screen.findByText(/Nincs találat/)).toBeTruthy();
    expect(searchProviders).toHaveBeenCalledWith('nemlétező', 'c1');
  });

  it('lists providers and opens the detail page', async () => {
    searchProviders.mockResolvedValue([
      {
        id: 'p1', name: 'Dr. Teszt', description: null, publicContact: null, address: 'Debrecen', latitude: null,
        longitude: null, rating: { average: 4.5, total: 2 }, photos: [], bookingEnabled: true, locationPrecise: false,
        services: [{ id: 's1', name: 'Kontroll', durationMinutes: 30, categoryId: 'c1', categoryName: 'Fogászat' }],
      },
    ]);
    await render(<SearchScreen />);
    await fireEvent.press(screen.getByRole('button', { name: 'Keresés' }));
    await fireEvent.press(await screen.findByLabelText('Dr. Teszt adatlapja'));
    expect(router.push).toHaveBeenCalledWith({ pathname: '/providers/[id]', params: { id: 'p1' } });
    expect(searchProviders).toHaveBeenCalledWith('', undefined);
  });

  it('links providers to the website login', async () => {
    const open = jest.spyOn(Linking, 'openURL').mockResolvedValue(undefined);
    await render(<SearchScreen />);
    await fireEvent.press(screen.getByRole('button', { name: 'Szolgáltatóknak: belépés a weboldalon' }));
    expect(open).toHaveBeenCalledWith('http://localhost:8080/login');
  });
});
