import axios from 'axios';

export const TOKEN_KEY = 'contactbook.token';

/** The JWT is kept in localStorage, so a page refresh does not sign the user out. */
export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (token) => localStorage.setItem(TOKEN_KEY, token),
  clear: () => localStorage.removeItem(TOKEN_KEY),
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
