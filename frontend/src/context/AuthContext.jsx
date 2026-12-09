import React, { createContext, useContext, useState } from 'react';
import client from '../api/client';

const AuthContext = createContext(null);

function loadStoredAuth() {
  try {
    const storedToken = localStorage.getItem('expacker_token');
    const storedUser = localStorage.getItem('expacker_user');
    if (storedToken && storedUser) {
      return { token: storedToken, user: JSON.parse(storedUser) };
    }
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

  // Login handler
  const login = async (email, password) => {
    const response = await client.post('/auth/login', { email, password });
    const { token: jwtToken, user: userData } = response.data;

    localStorage.setItem('expacker_token', jwtToken);
    localStorage.setItem('expacker_user', JSON.stringify(userData));

    setAuth({ token: jwtToken, user: userData });
    return userData;
  };

  // Register handler
  const register = async (name, email, password) => {
    const response = await client.post('/auth/register', { name, email, password });
    const { token: jwtToken, user: userData } = response.data;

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
