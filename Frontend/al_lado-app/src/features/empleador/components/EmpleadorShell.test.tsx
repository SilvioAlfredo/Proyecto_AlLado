import { describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen } from '@testing-library/react';
import { EmpleadorShell } from './EmpleadorShell';

/** #112 (ACC-03): landmarks del espacio empleador con nombre propio. */
vi.mock('@/features/auth/hooks/useAuth', () => ({
  useAuth: () => ({
    user: { email: 'e@demo.com', roles: ['ROLE_EMPLEADOR'] },
    userId: 2,
    loading: false,
    logout: vi.fn(),
  }),
}));

describe('EmpleadorShell', () => {
  it('el menú móvil se oculta en el mismo breakpoint en que aparece la barra lateral (#114)', () => {
    render(
      <EmpleadorShell>
        <p>Contenido</p>
      </EmpleadorShell>,
    );

    const lateral = screen.getByRole('complementary', { name: 'Espacio empleador' });
    const conmutador = screen.getByRole('button', { name: /espacio empleador/i });
    const muestraLateral = lateral.className.match(/\b(sm|md|lg|xl):flex\b/)?.[1];
    const ocultaConmutador = conmutador.parentElement!.className.match(/\b(sm|md|lg|xl):hidden\b/)?.[1];

    // Antes: el conmutador se ocultaba en md y la barra recién aparecía en lg,
    // así que entre 768 y 1023 px no había navegación del empleador.
    expect(lateral).toHaveClass('hidden');
    expect(muestraLateral).toBeDefined();
    expect(ocultaConmutador).toBe(muestraLateral);
  });

  it('la barra lateral y sus menús tienen nombre accesible', () => {
    render(
      <EmpleadorShell>
        <p>Contenido</p>
      </EmpleadorShell>,
    );

    const lateral = screen.getByRole('complementary', { name: 'Espacio empleador' });
    expect(lateral).toContainElement(
      screen.getByRole('navigation', { name: 'Menú del empleador' }),
    );

    fireEvent.click(screen.getByRole('button', { name: /espacio empleador/i }));

    expect(
      screen.getByRole('navigation', { name: 'Menú del empleador (móvil)' }),
    ).toBeInTheDocument();
    expect(screen.getByText('Contenido')).toBeInTheDocument();
  });
});
