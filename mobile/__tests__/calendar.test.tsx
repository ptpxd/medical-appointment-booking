import { fireEvent, render, screen } from '@testing-library/react-native';

import { CalendarPicker, monthGrid } from '@/components/CalendarPicker';

describe('CalendarPicker', () => {
  it('builds a Monday-first month grid', async () => {
    // 2027. február 1. hétfő, 28 nap.
    expect(monthGrid({ year: 2027, month: 2 }).slice(0, 2)).toEqual([1, 2]);
    expect(monthGrid({ year: 2027, month: 2 })).toHaveLength(28);
    // 2027. január 1. péntek: 4 üres hely előtte.
    expect(monthGrid({ year: 2027, month: 1 }).slice(0, 5)).toEqual([null, null, null, null, 1]);
  });

  it('picks a day as yyyy-MM-dd and can move between months', async () => {
    const onChange = jest.fn();
    await render(<CalendarPicker label="Ettől" value={undefined} onChange={onChange} today={new Date(2027, 0, 10)} />);
    await fireEvent.press(screen.getByRole('button', { name: 'Nincs megadva' }));
    expect(screen.getByText('2027. január')).toBeTruthy();
    await fireEvent.press(screen.getByRole('button', { name: 'Következő hónap' }));
    expect(screen.getByText('2027. február')).toBeTruthy();
    await fireEvent.press(screen.getByRole('button', { name: '2027. február 3.' }));
    expect(onChange).toHaveBeenCalledWith('2027-02-03');
  });
});
