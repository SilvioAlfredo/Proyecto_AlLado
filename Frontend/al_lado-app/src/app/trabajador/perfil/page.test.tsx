import { describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import MiPerfilPage from './page';
import { trabajadorService } from '@/features/usuario/services/trabajadorService';

/**
 * #114 (ACC-05): con el nombre vacío, el encabezado del perfil quedaba como un
 * <h2> sin texto (empty-heading).
 */
vi.mock('@/features/auth/hooks/useAuth', () => ({
  useAuth: () => ({
    user: { email: 'tomas@demo.com', roles: ['ROLE_TRABAJADOR'] },
    userId: 9,
    loading: false,
  }),
}));
vi.mock('@/features/usuario/services/trabajadorService', () => ({
  trabajadorService: { obtenerPorId: vi.fn(), actualizarPerfil: vi.fn() },
}));
vi.mock('@/features/usuario/hooks/useEstadisticasTrabajador', () => ({
  useEstadisticasTrabajador: () => ({ isPending: false, error: null, data: undefined, refetch: vi.fn() }),
}));

function renderPage() {
  return render(
    <QueryClientProvider client={new QueryClient()}>
      <MiPerfilPage />
    </QueryClientProvider>,
  );
}

describe('MiPerfilPage', () => {
  it('sin nombre, el encabezado del perfil tiene texto', async () => {
    vi.mocked(trabajadorService.obtenerPorId).mockResolvedValue({
      id: 9,
      nombre: '',
      email: 'tomas@demo.com',
    });
    renderPage();

    expect(
      await screen.findByRole('heading', { level: 2, name: 'Nombre sin completar' }),
    ).toBeInTheDocument();
  });

  it('con nombre, el encabezado muestra el nombre del trabajador', async () => {
    vi.mocked(trabajadorService.obtenerPorId).mockResolvedValue({
      id: 9,
      nombre: 'Tomás',
      email: 'tomas@demo.com',
    });
    renderPage();

    expect(await screen.findByRole('heading', { level: 2, name: 'Tomás' })).toBeInTheDocument();
  });
});
