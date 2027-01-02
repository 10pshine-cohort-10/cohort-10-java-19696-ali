import { describe, expect, it } from 'vitest';
import {
  emailError,
  newPasswordError,
  phoneError,
  validateLogin,
  validatePasswordChange,
  validateRegistration,
} from './validation.js';

const registration = {
  firstName: 'Sara',
  lastName: 'Ahmed',
  email: 'sara@example.com',
  phone: '',
  password: 'Passw0rd!',
  confirmPassword: 'Passw0rd!',
};

describe('email and phone', () => {
  it.each(['sara@example.com', ' sara.ahmed+work@mail.example.pk '])('accepts %s', (email) => {
    expect(emailError(email)).toBe('');
  });

  it.each(['sara', 'sara@', 'sara@example', 'sa ra@example.com', `${'a'.repeat(250)}@example.com`])(
    'rejects %s',
    (email) => expect(emailError(email)).not.toBe(''),
  );

  it.each(['+923001234567', '0300-1234567', '+1 (555) 123-4567'])('accepts %s', (phone) => {
    expect(phoneError(phone)).toBe('');
  });

  it.each(['12345', '-------', '0300 CALL ME', '+123456789012345678901'])('rejects %s', (phone) => {
    expect(phoneError(phone)).not.toBe('');
  });
});

describe('new password', () => {
  it('needs 8 characters, a letter and a number', () => {
    expect(newPasswordError('Passw0rd')).toBe('');
    ['', 'Pass1', 'password', '12345678'].forEach((value) => expect(newPasswordError(value)).not.toBe(''));
  });

  it('counts bytes, like the API', () => {
    expect(newPasswordError(`a1${'x'.repeat(70)}`)).toBe('');
    expect(newPasswordError(`a1${'x'.repeat(71)}`)).toMatch(/too long/);
    expect(newPasswordError(`a1${'ع'.repeat(36)}`)).toMatch(/too long/);
  });
});

describe('forms', () => {
  it('login needs both fields', () => {
    expect(Object.keys(validateLogin({ identifier: ' ', password: '' }))).toEqual(['identifier', 'password']);
    expect(validateLogin({ identifier: 'sara@example.com', password: 'x' })).toEqual({});
  });

  it('registration works with an email address, a phone number, or both', () => {
    expect(validateRegistration(registration)).toEqual({});
    expect(validateRegistration({ ...registration, email: '', phone: '+923001234567' })).toEqual({});
    expect(validateRegistration({ ...registration, phone: '+923001234567' })).toEqual({});
    expect(validateRegistration({ ...registration, email: ' ' })).toEqual({
      email: 'Enter an email address or a phone number',
    });
  });

  it('registration checks names and the repeated password', () => {
    const errors = validateRegistration({
      ...registration,
      firstName: ' ',
      lastName: 'x'.repeat(101),
      confirmPassword: 'Passw0rd?',
    });
    expect(errors).toEqual({
      firstName: 'Enter your first name',
      lastName: 'Use at most 100 characters',
      confirmPassword: 'The passwords do not match',
    });
  });

  it('a password change needs a different new password', () => {
    const change = { currentPassword: 'OldPassw0rd', newPassword: 'NewPassw0rd', confirmPassword: 'NewPassw0rd' };
    expect(validatePasswordChange(change)).toEqual({});
    expect(validatePasswordChange({ ...change, currentPassword: 'NewPassw0rd' }).newPassword).toMatch(/different/);
    expect(Object.keys(validatePasswordChange({ currentPassword: '', newPassword: '', confirmPassword: '' }))).toEqual([
      'currentPassword',
      'newPassword',
      'confirmPassword',
    ]);
  });
});
