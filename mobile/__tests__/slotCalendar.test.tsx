import { fireEvent, render, screen } from '@testing-library/react-native';

import { groupByHour, SlotCalendar } from '@/components/SlotCalendar';
import { dayTitle } from '@/domain/calendar';

const slots = [
  { id: 'c', startsAt: '2099-02-05T14:00:00+01:00' },
  { id: 'b', startsAt: '2099-02-03T09:30:00+01:00' },
  { id: 'a', startsAt: '2099-02-03T09:00:00+01:00' },
  { id: 'd', startsAt: '2099-02-03T10:15:00+01:00' },
  { id: 'e', startsAt: '2099-04-01T08:00:00+02:00' },
];

describe('SlotCalendar', () => {
  it('groups a day by hour and names days in Hungarian', () => {
    expect(groupByHour(slots.slice(1, 4).sort((x, y) => x.startsAt.localeCompare(y.startsAt))).map((g) => g.label))
      .toEqual(['09:00–10:00', '10:00–11:00']);
    expect(dayTitle('2099-02-03')).toBe('2099. február 3., kedd');
  });

  it('shows daily counts, starts on the first free day and lists its slots by hour', async () => {
    const onSelect = jest.fn();
    await render(<SlotCalendar slots={slots} onSelect={onSelect} />);
    expect(screen.getByText('2099. február')).toBeTruthy();
    expect(screen.getByLabelText('2099. február 3., kedd, 3 szabad időpont')).toBeTruthy();
    expect(screen.getByLabelText('2099. február 4., szerda, nincs szabad időpont')).toBeTruthy();
    expect(screen.queryByRole('button', { name: /február 4\./ })).toBeNull();
    expect(screen.getByText('09:00–10:00')).toBeTruthy();
    expect(screen.getByText('10:00–11:00')).toBeTruthy();

    await fireEvent.press(screen.getByRole('button', { name: '2099. február 3., kedd 09:30' }));
    expect(onSelect).toHaveBeenCalledWith({ id: 'b', startsAt: '2099-02-03T09:30:00+01:00' });

    await fireEvent.press(screen.getByRole('button', { name: '2099. február 5., csütörtök, 1 szabad időpont' }));
    expect(screen.getByText('14:00–15:00')).toBeTruthy();
    expect(screen.queryByText('09:00–10:00')).toBeNull();
  });

  it('pages only within the months that have free slots', async () => {
    await render(<SlotCalendar slots={slots} onSelect={jest.fn()} />);
    expect(screen.getByRole('button', { name: 'Előző hónap' })).toBeDisabled();
    await fireEvent.press(screen.getByRole('button', { name: 'Következő hónap' }));
    expect(screen.getByText('2099. március')).toBeTruthy();
    expect(screen.getByText(/Ebben a hónapban nincs szabad időpont/)).toBeTruthy();
    await fireEvent.press(screen.getByRole('button', { name: 'Következő hónap' }));
    expect(screen.getByText('2099. április')).toBeTruthy();
    expect(screen.getByText('08:00–09:00')).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Következő hónap' })).toBeDisabled();
  });

  it('opens on the day of the already chosen slot and can be read-only', async () => {
    await render(<SlotCalendar slots={slots} selectedId="c" readOnly />);
    expect(screen.getByText('14:00–15:00')).toBeTruthy();
    expect(screen.getByText('14:00')).toBeTruthy();
    expect(screen.queryByRole('button', { name: /14:00$/ })).toBeNull();
  });

  it('says so when there is nothing free', async () => {
    await render(<SlotCalendar slots={[]} emptyText="Most nincs másik szabad időpont." />);
    expect(screen.getByText('Most nincs másik szabad időpont.')).toBeTruthy();
  });
});
