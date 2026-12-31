import { AxiosError } from 'axios';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import { login, register } from './auth.js';
import client, { getErrorMessage, setSessionRejectedHandler, TOKEN_KEY, tokenStore } from './client.js';

const onRejected = vi.fn();
let adapter;

/** Answers every request like a server would. */
const answer = (status, data = {}) => async (config) => {
  const response = { status, data, config, headers: {} };
  if (status < 400) return response;
  throw new AxiosError('failed', AxiosError.ERR_BAD_REQUEST, config, {}, response);
};

beforeEach(() => {
  adapter = client.defaults.adapter;
  onRejected.mockReset();
  setSessionRejectedHandler(onRejected);
});
afterEach(() => {
  client.defaults.adapter = adapter;
});

it('sends the stored token, and no header without one', async () => {
  client.defaults.adapter = answer(200);
  expect((await client.get('/x')).config.headers.get('Authorization')).toBeUndefined();
  tokenStore.set('abc');
  expect((await client.get('/x')).config.headers.get('Authorization')).toBe('Bearer abc');
});

it('reports a rejected token once the API answers 401', async () => {
  tokenStore.set('abc');
  client.defaults.adapter = answer(401);
  await expect(client.get('/x')).rejects.toThrow();
  expect(onRejected).toHaveBeenCalledTimes(1);
});

it('does not end the session for a wrong password, another error or an old token', async () => {
  client.defaults.adapter = answer(401);
  await expect(client.post('/auth/login')).rejects.toThrow();

  tokenStore.set('abc');
  client.defaults.adapter = answer(500);
  await expect(client.get('/x')).rejects.toThrow();

  client.defaults.adapter = async (config) => {
    tokenStore.set('newer');
    return answer(401)(config);
  };
  await expect(client.get('/x')).rejects.toThrow();
  expect(onRejected).not.toHaveBeenCalled();
});

it('keeps the session in memory when the browser refuses to store it', () => {
  const denied = () => {
    throw new DOMException('denied', 'SecurityError');
  };
  const spies = ['getItem', 'setItem', 'removeItem'].map((name) =>
    vi.spyOn(Storage.prototype, name).mockImplementation(denied),
  );
  expect(tokenStore.get()).toBeNull();
  tokenStore.set('abc');
  expect(tokenStore.get()).toBe('abc');
  tokenStore.clear();
  expect(tokenStore.get()).toBeNull();

  spies.forEach((spy) => spy.mockRestore());
  tokenStore.set('saved');
  expect(localStorage.getItem(TOKEN_KEY)).toBe('saved');
});

it('sends phone numbers with plain spaces', async () => {
  client.defaults.adapter = async (config) => ({ status: 200, data: JSON.parse(config.data), config, headers: {} });
  expect((await register({ phone: '+92\u00a0300\u00a01234567' })).phone).toBe('+92 300 1234567');
  expect((await register({ email: 'a@example.com' })).phone).toBeUndefined();
  expect((await login('0300\u00a01234567', 'x')).identifier).toBe('0300 1234567');
});

it('turns errors into sentences', () => {
  expect(getErrorMessage({ response: { data: { message: 'From the API' } } })).toBe('From the API');
  expect(getErrorMessage({ response: { data: '' } })).toMatch(/server is not responding properly/);
  expect(getErrorMessage({})).toMatch(/could not reach the server/);
});
