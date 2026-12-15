import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { login } from '@/services/requestService';
import { designTokens } from '@/theme';
import { renderWithProviders } from '@/tests/helpers/render';
import Login from '../index';

// jest.mock is hoisted — factory self-contained, no external refs
jest.mock('@/services/requestService', () => ({
  login: jest.fn(),
}));

function hexToRgb(hex: string) {
  const value = hex.replace('#', '');
  const full = value.length === 3 ? value.split('').map((char) => char + char).join('') : value;
  return `rgb(${parseInt(full.slice(0, 2), 16)}, ${parseInt(full.slice(2, 4), 16)}, ${parseInt(full.slice(4, 6), 16)})`;
}

describe('Login page', () => {
  const originalNodeEnv = process.env.NODE_ENV;

  beforeEach(() => {
    jest.clearAllMocks();
  });

  afterEach(() => {
    process.env.NODE_ENV = originalNodeEnv;
  });

  it('renders Sign in button and calls login on submit', async () => {
    const user = userEvent.setup();
    (login as jest.Mock).mockResolvedValue({
      code: 200,
      data: { user: { id: 'u-1', displayName: 'admin' }, token: 'jwt' },
    });

    renderWithProviders(<Login />);
    const btn = screen.getByRole('button', { name: /Sign in/i });
    expect(btn).toBeInTheDocument();

    await user.click(btn);
    await waitFor(() => expect(login).toHaveBeenCalled());
  });

  it('does not prefill credentials in production', () => {
    process.env.NODE_ENV = 'production';

    renderWithProviders(<Login />);

    expect(screen.getByLabelText('Username')).toHaveValue('');
    expect(screen.getByLabelText('Password')).toHaveValue('');
  });

  it('uses the shared theme background instead of a purple gradient', () => {
    const { container } = renderWithProviders(<Login />);
    const surfaces = Array.from(container.querySelectorAll('div'));

    expect(
      surfaces.some((element) => window.getComputedStyle(element).backgroundImage.includes('gradient')),
    ).toBe(false);
    expect(
      surfaces.some(
        (element) =>
          window.getComputedStyle(element).backgroundColor ===
          hexToRgb(designTokens.color.background),
      ),
    ).toBe(true);
  });
});
