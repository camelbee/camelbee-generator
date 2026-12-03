import { describe, it, expect, vi } from 'vitest';
import { fireEvent, screen } from '@testing-library/react';
import { renderWithProviders } from './test/renderWithProviders';
import App from './App';

// The canvas/form children are exercised by their own concerns; here we
// isolate App's own logic (header chrome + generate-time validation).
vi.mock('./components/ProjectForm', () => ({ default: () => <div data-testid="project-form" /> }));
vi.mock('./components/DesignCanvas', () => ({ default: () => <div data-testid="design-canvas" /> }));
vi.mock('./services/api', () => ({
  generateProject: vi.fn(),
}));

describe('App', () => {
  it('renders the generator header and the generate action', () => {
    renderWithProviders(<App />);
    expect(screen.getByText('CAMEL BEE')).toBeInTheDocument();
    expect(screen.getByText('GENERATOR')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Generate Microservice/i })).toBeInTheDocument();
  });

  it('shows a validation error when generating with no interfaces', async () => {
    renderWithProviders(<App />);
    fireEvent.click(screen.getByRole('button', { name: /Generate Microservice/i }));
    expect(await screen.findByText('Add at least one interface.')).toBeInTheDocument();
  });
});
