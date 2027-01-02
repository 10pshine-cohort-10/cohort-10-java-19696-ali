import { createContext, use, useCallback, useEffect, useMemo, useRef, useState } from 'react';
import * as authApi from '../api/auth.js';
import { setSessionRejectedHandler, TOKEN_KEY, tokenStore } from '../api/client.js';
import * as usersApi from '../api/users.js';

const AuthContext = createContext(null);

const LOADING = { status: 'loading', user: null };
const SIGNED_OUT = { status: 'signedOut', user: null };

/**
 * Holds the session. `status` is one of:
 * loading (checking a stored token), signedIn, signedOut, or unavailable (the API could not be reached,
 * so the stored token is kept and the check can be retried).
 */
export function AuthProvider({ children }) {
  const [session, setSession] = useState(() => (tokenStore.get() ? LOADING : SIGNED_OUT));
  const latestLoad = useRef(0);
  const latestSignIn = useRef(0);

  const loadSession = useCallback(async () => {
    latestLoad.current += 1;
    const load = latestLoad.current;
    const token = tokenStore.get();
    if (!token) {
      setSession(SIGNED_OUT);
      return;
    }
    setSession(LOADING);
    let next;
    try {
      next = { status: 'signedIn', user: await usersApi.getProfile() };
    } catch {
      next = { status: 'unavailable', user: null };
    }
    // Skip the answer if a newer check started or the session changed meanwhile; a rejected token has already
    // been cleared.
    if (load === latestLoad.current && tokenStore.get() === token) setSession(next);
  }, []);

  useEffect(() => {
    setSessionRejectedHandler(() => {
      tokenStore.clear();
      setSession({ ...SIGNED_OUT, expired: true });
    });
    // Another tab signed in or out: follow it, so this tab never shows one user while acting as another.
    const onStorage = (event) => {
      if (event.key !== TOKEN_KEY && event.key !== null) return;
      if (tokenStore.get()) latestSignIn.current += 1;
      loadSession();
    };
    window.addEventListener('storage', onStorage);
    if (tokenStore.get()) loadSession();
    return () => {
      latestLoad.current += 1;
      window.removeEventListener('storage', onStorage);
      setSessionRejectedHandler(() => {});
    };
  }, [loadSession]);

  const value = useMemo(() => {
    // Only the latest sign-in or registration may start a session, even if an earlier one answers later.
    const signIn = async (request) => {
      latestSignIn.current += 1;
      const attempt = latestSignIn.current;
      const { token, user } = await request;
      if (attempt !== latestSignIn.current) return;
      tokenStore.set(token);
      setSession({ status: 'signedIn', user });
    };
    return {
      ...session,
      login: (identifier, password) => signIn(authApi.login(identifier, password)),
      register: (details) => signIn(authApi.register(details)),
      logout: () => {
        latestSignIn.current += 1;
        tokenStore.clear();
        setSession(SIGNED_OUT);
      },
      retry: loadSession,
    };
  }, [session, loadSession]);

  return <AuthContext value={value}>{children}</AuthContext>;
}

export function useAuth() {
  const context = use(AuthContext);
  if (!context) throw new Error('useAuth must be used inside <AuthProvider>');
  return context;
}
