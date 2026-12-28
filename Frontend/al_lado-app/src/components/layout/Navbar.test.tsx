import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, within } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Navbar } from './Navbar';
import { notificacionesService } from '@/features/notificaciones/services/notificacionesService';

/**
 * #114 (ACC-05): la campana tenía aria-label "Notificaciones" pero mostraba el
 * contador (label-content-name-mismatch, WCAG 2.5.3) en todas las pantallas
 * con sesión; sin sesión, "Ingresar" y "Sumate" eran un <a> con un <button>.
 */
const sesion = vi.hoisted(() => ({
  actual: null as null | { user: { email: string; roles: string[] }; userId: number },
}));
vi.mock('@/features/auth/hooks/useAuth', () => ({
  useAuth: () => sesion.actual ?? { user: null, userId: null },
}));
vi.mock('@/features/notificaciones/services/notificacionesService', () => ({
  notificacionesService: { noLeidas: vi.fn() },
}));

function renderNavbar() {
  return render(
    <QueryClientProvider client={new QueryClient()}>
      <Navbar />
    </QueryClientProvider>,
  );
}

describe('Navbar', () => {
  beforeEach(() => {
    sesion.actual = null;
  });

  it('el nombre de la campana incluye el contador visible de no leídas', async () => {
    sesion.actual = { user: { email: 'emilia@demo.com', roles: ['ROLE_EMPLEADOR'] }, userId: 7 };
    vi.mocked(notificacionesService.noLeidas).mockResolvedValue(3);
    renderNavbar();

    const campana = await screen.findByRole('link', { name: 'Notificaciones, 3 sin leer' });

    expect(campana).toHaveAttribute('href', '/empleador/notificaciones');
    expect(campana).not.toHaveAttribute('aria-label');
  });

  it('sin no leídas la campana se llama solo "Notificaciones"', async () => {
    sesion.actual = { user: { email: 'tomas@demo.com', roles: ['ROLE_TRABAJADOR'] }, userId: 9 };
    vi.mocked(notificacionesService.noLeidas).mockResolvedValue(0);
    renderNavbar();

    expect(await screen.findByRole('link', { name: 'Notificaciones' })).toHaveAttribute(
      'href',
      '/trabajador/notificaciones',
    );
  });

  it('para un admin la campana lleva a los reportes y conserva su nombre', async () => {
    sesion.actual = { user: { email: 'ada@demo.com', roles: ['ROLE_ADMIN'] }, userId: 1 };
    vi.mocked(notificacionesService.noLeidas).mockResolvedValue(12);
    renderNavbar();

    expect(
      await screen.findByRole('link', { name: 'Reportes de la comunidad, 9+ sin leer' }),
    ).toHaveAttribute('href', '/admin/reportes');
  });

  it('sin sesión "Ingresar" y "Sumate" son enlaces sin un botón anidado', () => {
    renderNavbar();

    for (const [nombre, href] of [
      ['Ingresar', '/login'],
      ['Sumate', '/register'],
    ]) {
      const enlace = screen.getByRole('link', { name: nombre });
      expect(enlace).toHaveAttribute('href', href);
      expect(within(enlace).queryByRole('button')).not.toBeInTheDocument();
    }
  });
});
