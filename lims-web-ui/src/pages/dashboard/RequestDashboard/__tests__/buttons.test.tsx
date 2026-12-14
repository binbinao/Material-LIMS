import { screen } from '@testing-library/react';
import { request } from '@umijs/max';
import { renderWithProviders } from '@/tests/helpers/render';
import { designTokens } from '@/theme';
import RequestDashboard from '../index';

jest.mock('echarts-for-react', () => ({
  __esModule: true,
  default: ({ option }: { option: any }) => (
    <div data-testid="request-status-chart">
      {option.series[0].data.map((item: any) => (
        <span key={item.name} style={{ color: item.itemStyle?.color }}>
          {item.name}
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
});
