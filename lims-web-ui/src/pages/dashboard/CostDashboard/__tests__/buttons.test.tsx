import { screen } from '@testing-library/react';
import { getCostStats } from '@/services/requestService';
import { renderWithProviders } from '@/tests/helpers/render';
import { designTokens } from '@/theme';
import CostDashboard from '../index';

jest.mock('echarts-for-react', () => ({
  __esModule: true,
  default: ({ option }: { option: any }) => (
    <div data-testid="cost-chart">
      {option.series[0].data.map((value: number, index: number) => (
        <span key={index} style={{ color: option.series[0].itemStyle?.color }}>
          {value}
        </span>
      ))}
    </div>
  ),
}));

describe('CostDashboard', () => {
  beforeEach(() => {
    (getCostStats as jest.Mock).mockResolvedValue({
      code: 200,
      data: { totalCost: 1000, requestCount: 2, costByBrand: { 'Brand A': 1000 } },
    });
  });

  it('renders without interactive buttons (read-only dashboard)', () => {
    const { container } = renderWithProviders(<CostDashboard />);
    expect(container.querySelectorAll('button').length).toBe(0);
  });

  it('uses the theme token color for the cost chart', async () => {
    renderWithProviders(<CostDashboard />);

    const chart = await screen.findByTestId('cost-chart');
    expect(chart.querySelector('span')).toHaveStyle({ color: designTokens.color.accent });
  });

  it('shows loading indicators instead of zero while cost data is loading', () => {
    (getCostStats as jest.Mock).mockReturnValue(new Promise(() => {}));

    renderWithProviders(<CostDashboard />);

    expect(screen.getAllByRole('status', { name: 'Loading...' }).length).toBeGreaterThan(0);
    expect(screen.queryByText('¥0.00')).not.toBeInTheDocument();
  });

  it('guides the user to view requests when there is no cost data', async () => {
    (getCostStats as jest.Mock).mockResolvedValue({
      code: 200,
      data: { totalCost: 0, requestCount: 0, costByBrand: {} },
    });

    renderWithProviders(<CostDashboard />);

    expect(await screen.findByText(/No cost data yet/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /View Requests/i })).toBeInTheDocument();
  });
});
