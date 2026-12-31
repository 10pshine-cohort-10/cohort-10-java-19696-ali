import client from './client.js';

export const getProfile = async () => (await client.get('/users/me')).data;

export const changePassword = (currentPassword, newPassword) =>
  client.put('/users/me/password', { currentPassword, newPassword });
