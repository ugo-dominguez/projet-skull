import { getToken } from '../models/SessionModel.js';

export async function apiRequest(baseUrl, endpoint, options = {}) {
    const headers = { 'Content-Type': 'application/json', ...options.headers };

    if (options.auth !== false) {
        const token = getToken();
        if (token) headers.Authorization = `Bearer ${token}`;
    }

    const response = await fetch(`${baseUrl}${endpoint}`, { ...options, headers });

    if (!response.ok) {
        const body = await response.json().catch(() => null);
        const error = new Error(body?.message || `Erreur ${response.status}`);
        error.status = response.status;
        throw error;
    }
    return response.status === 204 ? null : response.json();
}

export function errorMessage(err, fallback) {
    return err.status ? err.message : fallback;
}