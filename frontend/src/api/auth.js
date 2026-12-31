import client from './client.js';

export const register = async (details) => (await client.post('/auth/register', details)).data;

export const login = async (identifier, password) =>
  (await client.post('/auth/login', { identifier, password })).data;
