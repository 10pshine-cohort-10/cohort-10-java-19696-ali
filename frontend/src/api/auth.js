import client from './client.js';

// Numbers copied from web pages often contain non-breaking spaces, which the API does not accept.
const withPlainSpaces = (text) => text?.replace(/\s/g, ' ');

export const register = async (details) =>
  (await client.post('/auth/register', { ...details, phone: withPlainSpaces(details.phone) })).data;

export const login = async (identifier, password) =>
  (await client.post('/auth/login', { identifier: withPlainSpaces(identifier), password })).data;
