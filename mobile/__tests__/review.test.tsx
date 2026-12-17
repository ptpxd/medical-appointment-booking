import { fireEvent, render, screen } from '@testing-library/react-native';

import { api } from '@/api/endpoints';
import WriteReviewScreen from '@/app/providers/[id]/review';

jest.mock('expo-router', () => ({ useLocalSearchParams: () => ({ id: 'p1' }) }));
jest.mock('@/api/endpoints', () => ({ api: { submitReview: jest.fn() } }));

const submitReview = api.submitReview as jest.Mock;

describe('WriteReviewScreen', () => {
  beforeEach(() => submitReview.mockReset());

  it('validates fields before sending', async () => {
    await render(<WriteReviewScreen />);
    await fireEvent.press(screen.getByRole('button', { name: 'Vélemény beküldése' }));
    expect(screen.getByText('A becenév 2–40 karakter lehet.')).toBeTruthy();
    expect(screen.getByText('Válasszon 1 és 5 közötti értékelést.')).toBeTruthy();
    expect(submitReview).not.toHaveBeenCalled();
  });

  it('always answers with the same neutral message', async () => {
    submitReview.mockResolvedValue(null);
    await render(<WriteReviewScreen />);
    await fireEvent.changeText(screen.getByLabelText('Becenév'), 'Kati');
    await fireEvent.press(screen.getByRole('radio', { name: '4 csillag' }));
    await fireEvent.changeText(screen.getByLabelText('Vélemény'), 'Kedves és alapos.');
    await fireEvent.changeText(screen.getByLabelText('E-mail cím (nem jelenik meg)'), 'kati@example.test');
    await fireEvent.press(screen.getByRole('button', { name: 'Vélemény beküldése' }));
    expect(await screen.findByText(/Ha az e-mail címhez lezajlott foglalás tartozik/)).toBeTruthy();
    expect(submitReview).toHaveBeenCalledWith('p1', {
      nickname: 'Kati', rating: 4, body: 'Kedves és alapos.', email: 'kati@example.test',
    });
  });
});
