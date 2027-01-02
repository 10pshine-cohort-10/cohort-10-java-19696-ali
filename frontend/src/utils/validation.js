// Instant feedback for the account forms. The rules mirror the API, which checks everything again.

const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const PHONE = /^\+?[0-9\s\-()]{7,25}$/;

export const PASSWORD_RULE = 'Use at least 8 characters, with a letter and a number';

const withoutEmpty = (errors) => Object.fromEntries(Object.entries(errors).filter(([, message]) => message));

function nameError(value, label) {
  const name = value.trim();
  if (!name) return `Enter your ${label}`;
  return name.length > 100 ? 'Use at most 100 characters' : '';
}

export function emailError(value) {
  const email = value.trim();
  return email.length <= 254 && EMAIL.test(email) ? '' : 'Enter a valid email address, like name@example.com';
}

export function phoneError(value) {
  const phone = value.trim();
  const digits = phone.replace(/\D/g, '').length;
  // The API stores the number without spaces, dashes and brackets, in at most 20 characters.
  const stored = phone.replace(/[\s\-()]/g, '').length;
  return PHONE.test(phone) && digits >= 7 && stored <= 20 ? '' : 'Enter a valid phone number, like +92 300 1234567';
}

export function newPasswordError(value) {
  if (!value) return 'Enter a password';
  if (value.length < 8 || !/[A-Za-z]/.test(value) || !/\d/.test(value)) return PASSWORD_RULE;
  // BCrypt reads 72 bytes, and characters outside plain English take more than one.
  return new TextEncoder().encode(value).length > 72 ? 'This password is too long. Use a shorter one' : '';
}

const confirmationError = (password, confirmation) => {
  if (!confirmation) return 'Enter the password again';
  return password === confirmation ? '' : 'The passwords do not match';
};

export function validateLogin({ identifier, password }) {
  return withoutEmpty({
    identifier: identifier.trim() ? '' : 'Enter your email address or phone number',
    password: password ? '' : 'Enter your password',
  });
}

export function validateRegistration({ firstName, lastName, email, phone, password, confirmPassword }) {
  const hasEmail = Boolean(email.trim());
  const hasPhone = Boolean(phone.trim());
  const missingContact = hasPhone ? '' : 'Enter an email address or a phone number';
  return withoutEmpty({
    firstName: nameError(firstName, 'first name'),
    lastName: nameError(lastName, 'last name'),
    email: hasEmail ? emailError(email) : missingContact,
    phone: hasPhone ? phoneError(phone) : '',
    password: newPasswordError(password),
    confirmPassword: confirmationError(password, confirmPassword),
  });
}

export function validatePasswordChange({ currentPassword, newPassword, confirmPassword }) {
  const isSame = newPassword !== '' && newPassword === currentPassword;
  return withoutEmpty({
    currentPassword: currentPassword ? '' : 'Enter your current password',
    newPassword: isSame ? 'Choose a password that is different from the current one' : newPasswordError(newPassword),
    confirmPassword: confirmationError(newPassword, confirmPassword),
  });
}
