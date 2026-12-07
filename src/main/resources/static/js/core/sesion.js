/* =========================================================
   MZ Sublimaciones — Sesión y peticiones autenticadas (JWT)
   ========================================================= */

(function () {
  'use strict';

  const API_BASE = '';
  const TOKEN_KEY = 'mzsub_token';
  const AUTH_KEY = 'mzsub_user';

  function getUser() {
    try {
      return JSON.parse(localStorage.getItem(AUTH_KEY));
    } catch (e) {
      return null;
    }
  }

  function getToken() {
    return localStorage.getItem(TOKEN_KEY);
  }

  function saveSession(token, user) {
    localStorage.setItem(TOKEN_KEY, token);
    localStorage.setItem(AUTH_KEY, JSON.stringify(user));
  }

  function clearSession() {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(AUTH_KEY);
    fetch(`${API_BASE}/api/auth/logout`, {
      method: 'POST',
      credentials: 'same-origin'
    }).catch(() => {});
  }

  function authFetch(url, options = {}) {
    const token = getToken();
    const headers = Object.assign({}, options.headers, {
      Authorization: token ? `Bearer ${token}` : ''
    });

    return fetch(url, Object.assign({ credentials: 'same-origin' }, options, { headers }));
  }

  async function registrarUsuario(nombre, email, password, apellido = '', telefono = '') {
    const res = await fetch(`${API_BASE}/api/auth/registro`, {
      method: 'POST',
      credentials: 'same-origin',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ nombre, apellido, email, telefono, password })
    });

    let data = null;
    try {
      data = await res.json();
    } catch (e) {
      /* respuesta sin body */
    }

    if (!res.ok) {
      const err = new Error((data && (data.error || data.message)) || 'No se pudo completar el registro.');
      err.status = res.status;
      throw err;
    }

    return data;
  }

  async function loginUsuario(email, password) {
    const res = await fetch(`${API_BASE}/api/auth/login`, {
      method: 'POST',
      credentials: 'same-origin',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email, password })
    });

    let data = null;
    try {
      data = await res.json();
    } catch (e) {
      /* respuesta sin body */
    }

    if (!res.ok) {
      const err = new Error((data && (data.error || data.message)) || 'Email o contraseña incorrectos.');
      err.status = res.status;
      throw err;
    }

    return data;
  }

  window.getUser = getUser;
  window.getToken = getToken;
  window.saveSession = saveSession;
  window.clearSession = clearSession;
  window.authFetch = authFetch;
  window.registrarUsuario = registrarUsuario;
  window.loginUsuario = loginUsuario;
})();

