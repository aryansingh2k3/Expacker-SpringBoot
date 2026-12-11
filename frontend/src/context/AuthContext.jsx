import React, { createContext, useContext, useState, useEffect } from 'react';
import client from '../api/client';

const AuthContext = createContext(null);

function isJwtExpired(token) {
  try {
    const parts = token.split('.');
    if (parts.length !== 3) return true;
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
    const payload = JSON.parse(atob(padded));
    if (typeof payload.exp !== 'number') return false;
    return payload.exp * 1000 <= Date.now();
  } catch {
    return true;
  }
}

function loadStoredAuth() {
  try {
    const storedToken = localStorage.getItem('expacker_token');
    const storedUser = localStorage.getItem('expacker_user');
    if (
      storedToken &&
      storedToken !== 'null' &&
      storedToken !== 'undefined' &&
      storedUser &&
      !isJwtExpired(storedToken)
    ) {
      return { token: storedToken, user: JSON.parse(storedUser) };
    }
    localStorage.removeItem('expacker_token');
    localStorage.removeItem('expacker_user');
  } catch (e) {
    console.error('Failed to restore auth session:', e);
    localStorage.removeItem('expacker_token');
    localStorage.removeItem('expacker_user');
  }
  return { token: null, user: null };
}

export function AuthProvider({ children }) {
  const [auth, setAuth] = useState(loadStoredAuth);
  const { user, token } = auth;
  const loading = false;

  useEffect(() => {
    const handleUnauthorized = () => {
      setAuth({ token: null, user: null });
    };
    window.addEventListener('expacker:unauthorized', handleUnauthorized);
    return () => window.removeEventListener('expacker:unauthorized', handleUnauthorized);
  }, []);

  // Login handler
  const login = async (email, password) => {
    const response = await client.post('/auth/login', { email, password });
    const { token: jwtToken, user: userData } = response.data || {};
    if (!jwtToken || typeof jwtToken !== 'string' || !userData) {
      throw new Error('Invalid authentication response from server.');
    }

    localStorage.setItem('expacker_token', jwtToken);
    localStorage.setItem('expacker_user', JSON.stringify(userData));

    setAuth({ token: jwtToken, user: userData });
    return userData;
  };

  // Register handler
  const register = async (name, email, password) => {
    const response = await client.post('/auth/register', { name, email, password });
    const { token: jwtToken, user: userData } = response.data || {};
    if (!jwtToken || typeof jwtToken !== 'string' || !userData) {
      throw new Error('Invalid registration response from server.');
    }

    localStorage.setItem('expacker_token', jwtToken);
    localStorage.setItem('expacker_user', JSON.stringify(userData));

    setAuth({ token: jwtToken, user: userData });
    return userData;
  };

  // Logout handler
  const logout = () => {
    localStorage.removeItem('expacker_token');
    localStorage.removeItem('expacker_user');
    setAuth({ token: null, user: null });
  };

  const value = {
    user,
    token,
    loading,
    isAuthenticated: !!token,
    login,
    register,
    logout,
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
}
