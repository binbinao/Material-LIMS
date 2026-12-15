import { render, type RenderOptions } from '@testing-library/react';
import React from 'react';
import { AppThemeProvider } from '@/theme/AppThemeProvider';

export function renderWithProviders(ui: React.ReactElement, options?: RenderOptions) {
  return render(ui, { wrapper: AppThemeProvider, ...options });
}
