/** Közös expo-router mock a képernyőtesztekhez: a navigációs hívásokat rögzíti. */
export const router = { push: jest.fn(), replace: jest.fn(), navigate: jest.fn(), back: jest.fn() };
export const params: { current: Record<string, string> } = { current: {} };
