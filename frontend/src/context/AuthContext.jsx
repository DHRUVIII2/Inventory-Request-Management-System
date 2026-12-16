import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { apiRequest } from '../api/client';

const AuthContext = createContext(null);

const TOKEN_KEY = 'irms_auth_token';
const USER_KEY = 'irms_auth_user';

export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => localStorage.getItem(TOKEN_KEY) || '');
  const [user, setUser] = useState(() => {
    try {
      const saved = localStorage.getItem(USER_KEY);
      return saved ? JSON.parse(saved) : null;
    } catch {
      return null;
    }
  });
  const [initializing, setInitializing] = useState(Boolean(localStorage.getItem(TOKEN_KEY)));
  const [sessionMessage, setSessionMessage] = useState('');

  const persistSession = useCallback((nextToken, nextUser) => {
    setToken(nextToken);
    setUser(nextUser);
    setSessionMessage('');
    localStorage.setItem(TOKEN_KEY, nextToken);
    localStorage.setItem(USER_KEY, JSON.stringify(nextUser));
  }, []);

  const logout = useCallback((message = '') => {
    setToken('');
    setUser(null);
    setSessionMessage(message);
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
  }, []);

  useEffect(() => {
    function handleUnauthorized() {
      logout('Your session expired or is invalid. Please sign in again.');
    }
    window.addEventListener('irms:unauthorized', handleUnauthorized);
    return () => {
      window.removeEventListener('irms:unauthorized', handleUnauthorized);
    };
  }, [logout]);

  useEffect(() => {
    let cancelled = false;
    if (!token) {
      setInitializing(false);
      return undefined;
    }

    apiRequest('/auth/me', { token })
      .then((me) => {
        if (!cancelled) {
          setUser(me);
          localStorage.setItem(USER_KEY, JSON.stringify(me));
        }
      })
      .catch((err) => {
        if (!cancelled && err.status === 401) {
          logout('Your session expired or is invalid. Please sign in again.');
        }
      })
      .finally(() => {
        if (!cancelled) {
          setInitializing(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [token, logout]);

  const login = useCallback(
    async (credentials) => {
      const data = await apiRequest('/auth/login', {
        method: 'POST',
        body: credentials,
      });
      persistSession(data.token, data.user);
      return data.user;
    },
    [persistSession]
  );

  const register = useCallback(
    async (payload) => {
      const data = await apiRequest('/auth/register', {
        method: 'POST',
        body: payload,
      });
      persistSession(data.token, data.user);
      return data.user;
    },
    [persistSession]
  );

  const clearSessionMessage = useCallback(() => {
    setSessionMessage('');
  }, []);

  return (
    <AuthContext.Provider
      value={{
        token,
        user,
        initializing,
        sessionMessage,
        clearSessionMessage,
        isAuthenticated: Boolean(token && user),
        login,
        register,
        logout: () => logout(''),
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return ctx;
}
