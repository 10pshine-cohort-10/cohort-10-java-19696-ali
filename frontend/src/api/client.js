import axios from 'axios';

export const TOKEN_KEY = 'contactbook.token';

// Set only when the browser refuses to save or remove the token (storage blocked or full). It then replaces
// the stored value in this tab, until the next refresh.
let unsaved;

const write = (token, save) => {
  try {
    save();
    unsaved = undefined;
  } catch {
    unsaved = { token };
  }
};

/**
 * The JWT is kept in localStorage, so a page refresh does not sign the user out. Without usable storage the
 * session still works, but only in this tab and until it is refreshed.
 */
export const tokenStore = {
  get: () => {
    if (unsaved) return unsaved.token;
    try {
      return localStorage.getItem(TOKEN_KEY);
    } catch {
      return null;
    }
  },
  set: (token) => write(token, () => localStorage.setItem(TOKEN_KEY, token)),
  clear: () => write(null, () => localStorage.removeItem(TOKEN_KEY)),
};

const bearer = (token) => (token ? `Bearer ${token}` : undefined);

const client = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 20_000,
});

client.interceptors.request.use((config) => {
  const authorization = bearer(tokenStore.get());
  if (authorization) config.headers.set('Authorization', authorization);
  return config;
});

let onSessionRejected = () => {};

/** Registers what happens when the API no longer accepts the stored token (expired or invalid). */
export function setSessionRejectedHandler(handler) {
  onSessionRejected = handler;
}

client.interceptors.response.use(undefined, (error) => {
  // Only the current token counts: a wrong password is a 401 without a token, and a late answer to a
  // request from an earlier session must not end the new one.
  const sent = error.config?.headers?.get('Authorization');
  if (error.response?.status === 401 && sent && sent === bearer(tokenStore.get())) {
    onSessionRejected();
  }
  return Promise.reject(error);
});

/** A sentence for the user: the API's own message when there is one. */
export function getErrorMessage(error) {
  const message = error.response?.data?.message;
  if (message) return message;
  return error.response
    ? 'The server is not responding properly. Try again in a moment.'
    : 'We could not reach the server. Check your connection and try again.';
}

export default client;
