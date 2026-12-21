import axios, { AxiosError, AxiosResponse } from 'axios';

export const api = axios.create({
    baseURL: process.env.NEXT_PUBLIC_API_URL || 'http://localhost:8080',
    headers: {
        'Content-Type': 'application/json',
    },
    timeout: 10000,
});

/**
 * Endpoints de autenticación públicos (permitAll en el backend).
 *
 * No llevan Bearer: el filtro JWT del backend evalúa cualquier cabecera
 * Authorization antes del permitAll y responde 401 si el token guardado venció,
 * lo que dejaba al usuario sin poder iniciar sesión. `/auth/password`,
 * `/auth/logout`, `/auth/me` y `/auth/verificacion-email` exigen sesión y sí lo llevan.
 */
const AUTH_PUBLICOS = new Set([
    '/auth/login',
    '/auth/register',
    '/auth/password/forgot',
    '/auth/password/reset',
    '/auth/verify-email',
]);

function esAuthPublico(url: string | undefined): boolean {
    if (!url) return false;
    const ruta = url.split('?')[0].replace(/^https?:\/\/[^/]+/, '').replace(/\/+$/, '');
    return AUTH_PUBLICOS.has(ruta);
}

// Interceptor de Peticiones (Inyección del JWT)
api.interceptors.request.use(
    (config) => {
        if (typeof window !== 'undefined' && !esAuthPublico(config.url)) {
            const token = localStorage.getItem('auth_token');

            if (token && config.headers) {
                config.headers.Authorization = `Bearer ${token}`;
            }
        }
        return config;
    },
    (error) => Promise.reject(error)
);

// Interceptor de Respuestas (Manejo Global de Errores - AL-FE-007 / MEJ-008)
api.interceptors.response.use(
    (response) => response,
    (error: AxiosError) => {
        const status = error.response?.status;
        const responseData = error.response?.data;

        // Parseo tolerante: extraer mensaje legible sea objeto, string plano o fallback
        let errorMessage = 'Ha ocurrido un error en la comunicación con el servidor.';
        if (typeof responseData === 'string' && responseData.trim() !== '') {
            errorMessage = responseData;
        } else if (responseData && typeof responseData === 'object') {
            const dataObj = responseData as Record<string, unknown>;
            const mensaje = dataObj.message ?? dataObj.error;
            if (typeof mensaje === 'string' && mensaje !== '') {
                errorMessage = mensaje;
            }
        }

        if (typeof window !== 'undefined') {
            const urlPeticion = error.config?.url ?? '';
            // El login/registro con credenciales inválidas no destruye la sesión actual
            const esPeticionDeAuth = urlPeticion.includes('/auth/login') || urlPeticion.includes('/auth/register');
            const enPantallaDeAcceso = ['/login', '/acceso-admin'].includes(window.location.pathname);

            // 401 (token expirado/inválido): la sesión ya no sirve, se borra
            // completa y se vuelve al login para no mostrar datos de la cuenta
            // anterior (AL-FE-007 / MEJ-008)
            const tieneToken = Boolean(localStorage.getItem('auth_token'));
            if (status === 401 && tieneToken && !esPeticionDeAuth && !enPantallaDeAcceso) {
                ['auth_token', 'user_email', 'user_roles', 'user_id', 'user_nombre'].forEach((key) =>
                    localStorage.removeItem(key)
                );
                window.location.href = window.location.pathname.startsWith('/admin') ? '/acceso-admin' : '/login';
            }

            // 403 Forbidden: autenticado pero sin permisos -> NO desloguear,
            // solo registrar y propagar el error para que el componente lo maneje
            if (status === 403) {
                console.warn('Acceso denegado (403 Forbidden): El usuario carece de permisos para este recurso.');
            }
        }

        // Adjuntar mensaje normalizado al error antes de propagarlo
        if (error.response) {
            (error.response as AxiosResponse & { friendlyMessage?: string }).friendlyMessage =
                errorMessage;
        }

        return Promise.reject(error);
    }
);

export default api;