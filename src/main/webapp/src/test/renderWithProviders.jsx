import { render } from '@testing-library/react';
import { ThemeProvider } from '@mui/material';
import theme from '../theme';
import { DesignProvider } from '../store';

// Wraps a component in the same providers main.jsx uses (MUI theme + design store).
export function renderWithProviders(ui, options) {
  return render(
    <ThemeProvider theme={theme}>
      <DesignProvider>{ui}</DesignProvider>
    </ThemeProvider>,
    options,
  );
}
