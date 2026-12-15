import { screen } from '@testing-library/react';
import { request } from '@umijs/max';
import { renderWithProviders } from '@/tests/helpers/render';
import { designTokens } from '@/theme';
import RequestDashboard from '../index';

jest.mock('echarts-for-react', () => ({
  __esModule: true,
  default: ({ option }: { option: any }) => (
    <div data-testid={option.series[0].type === 'pie' ? 'request-status-chart' : 'brand-chart'}>
      {option.series[0].data.map((item: any, index: number) => (
        <span
          key={index}
          style={{ color: item?.itemStyle?.color ?? option.series[0].itemStyle?.color }}
        >
          {item?.name ?? String(item)}
        </span>
      ))}
    </div>
  ),
}));

describe('RequestDashboard', () => {
  beforeEach(() => {
    (request as jest.Mock).mockResolvedValue({
      code: 200,
      data: { byStatus: { DRAFT: 1 }, byBrand: { 'brand-001': 1 }, total: 1 },
    });
  });

  it('renders without interactive buttons (read-only dashboard)', () => {
    const { container } = renderWithProviders(<RequestDashboard />);
    expect(container.querySelectorAll('button').length).toBe(0);
  });

  it('shows localized request status using the theme token in the status chart', async () => {
    (request as jest.Mock).mockResolvedValue({
      code: 200,
      data: { byStatus: { SAMPLING: 1 }, byBrand: { 'brand-001': 1 }, total: 1 },
    });

    renderWithProviders(<RequestDashboard />);

    const status = await screen.findByText('Sampling');
    expect(status).toHaveStyle({ color: designTokens.color.accent });
    expect(screen.queryByText('SAMPLING')).not.toBeInTheDocument();
  });

  it('uses the theme token color for the brand chart', async () => {
    renderWithProviders(<RequestDashboard />);

    const brand = await screen.findByTestId('brand-chart');
    expect(brand.querySelector('span')).toHaveStyle({ color: designTokens.color.secondary });
  });

  it('shows loading indicators instead of zero while statistics are loading', () => {
    (request as jest.Mock).mockReturnValue(new Promise(() => {}));

    renderWithProviders(<RequestDashboard />);

    expect(screen.getAllByRole('status', { name: 'Loading...' }).length).toBeGreaterThan(0);
    expect(screen.queryByText('0')).not.toBeInTheDocument();
  });

  it('guides the user to view requests when there is no statistics data', async () => {
    (request as jest.Mock).mockResolvedValue({
      code: 200,
      data: { byStatus: {}, byBrand: {}, total: 0 },
    });

    renderWithProviders(<RequestDashboard />);

    expect(await screen.findByText(/No statistics yet/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /View Requests/i })).toBeInTheDocument();
  });
});
