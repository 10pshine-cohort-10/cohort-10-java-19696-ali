import { act, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as authApi from './api/auth.js';
import { TOKEN_KEY } from './api/client.js';
import * as usersApi from './api/users.js';
import App from './App.jsx';
import { AuthProvider } from './context/AuthContext.jsx';

vi.mock('./api/auth.js');
vi.mock('./api/users.js');

const ALI = {
  id: 1,
  firstName: 'Ali',
  lastName: 'Khan',
  email: 'ali@example.com',
  phone: null,
  createdAt: '2026-01-02T10:00:00Z',
};
const apiError = (status, data) => Object.assign(new Error('failed'), { response: { status, data } });

function open(path, { signedIn = false } = {}) {
  if (signedIn) localStorage.setItem(TOKEN_KEY, 'token');
  render(
    <MemoryRouter initialEntries={[path]}>
      <AuthProvider>
        <App />
      </AuthProvider>
    </MemoryRouter>,
  );
  return userEvent.setup();
}
const field = (label) => screen.getByLabelText(label);
const button = (name) => screen.getByRole('button', { name });
const profile = () => screen.findByRole('heading', { name: 'Ali Khan' });

beforeEach(() => {
  vi.resetAllMocks();
  usersApi.getProfile.mockResolvedValue(ALI);
});

describe('session', () => {
  it('sends a guest to the login screen', () => {
    open('/profile');
    expect(screen.getByRole('form', { name: 'Sign in' })).toBeInTheDocument();
    expect(usersApi.getProfile).not.toHaveBeenCalled();
  });

  it('restores a stored session and skips the login screen', async () => {
    open('/login', { signedIn: true });
    expect(await profile()).toBeInTheDocument();
  });

  it('keeps the session when the API is unreachable, and can retry', async () => {
    usersApi.getProfile.mockRejectedValueOnce(new Error('Network Error'));
    const user = open('/profile', { signedIn: true });

    await user.click(await screen.findByRole('button', { name: 'Try again' }));
    expect(await profile()).toBeInTheDocument();
    expect(localStorage.getItem(TOKEN_KEY)).toBe('token');
  });

  it('ignores the answer of an older check', async () => {
    let failFirst;
    usersApi.getProfile.mockReturnValueOnce(new Promise((_, reject) => (failFirst = reject)));
    open('/profile', { signedIn: true });
    act(() => window.dispatchEvent(new StorageEvent('storage', { key: TOKEN_KEY })));
    await profile();
    await act(async () => failFirst(new Error('Network Error')));
    expect(screen.getByRole('heading', { name: 'Ali Khan' })).toBeInTheDocument();
  });

  it('follows a logout in another tab', async () => {
    open('/profile', { signedIn: true });
    await profile();
    localStorage.clear();
    act(() => window.dispatchEvent(new StorageEvent('storage', { key: TOKEN_KEY })));
    expect(await screen.findByRole('form', { name: 'Sign in' })).toBeInTheDocument();
  });
});

describe('sign in', () => {
  it('explains missing fields and focuses the first one', async () => {
    const user = open('/login');
    await user.click(button('Sign in'));

    expect(field('Email address or phone number')).toHaveAccessibleDescription(
      'Enter your email address or phone number',
    );
    expect(field('Email address or phone number')).toHaveFocus();
    expect(field('Password')).toBeInvalid();
    expect(authApi.login).not.toHaveBeenCalled();
  });

  it('signs in, stores the token and opens the home screen', async () => {
    authApi.login.mockResolvedValue({ token: 'new-token', user: ALI });
    const user = open('/login');
    await user.type(field('Email address or phone number'), ' ali@example.com ');
    await user.type(field('Password'), 'Passw0rd!{Enter}');

    expect(await profile()).toBeInTheDocument();
    expect(authApi.login).toHaveBeenCalledWith('ali@example.com', 'Passw0rd!');
    expect(localStorage.getItem(TOKEN_KEY)).toBe('new-token');
  });

  it('shows the API message for wrong credentials and forgets it on the next change', async () => {
    authApi.login.mockRejectedValue(apiError(401, { message: 'Invalid email, phone number or password' }));
    const user = open('/login');
    await user.type(field('Email address or phone number'), 'ali@example.com');
    await user.type(field('Password'), 'wrong{Enter}');

    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid email, phone number or password');
    await user.type(field('Password'), 'x');
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('ignores a second submit while the first one runs', async () => {
    authApi.login.mockReturnValue(new Promise(() => {}));
    const user = open('/login');
    await user.type(field('Email address or phone number'), 'ali@example.com');
    await user.type(field('Password'), 'Passw0rd!');
    await user.dblClick(button('Sign in'));
    expect(authApi.login).toHaveBeenCalledTimes(1);
  });

  it('keeps the newest sign-in when an older one answers later', async () => {
    let answerFirst;
    authApi.login.mockReturnValue(new Promise((resolve) => (answerFirst = resolve)));
    authApi.register.mockResolvedValue({ token: 'second', user: { ...ALI, firstName: 'Sara' } });
    const user = open('/login');
    await user.type(field('Email address or phone number'), 'ali@example.com');
    await user.type(field('Password'), 'Passw0rd!{Enter}');
    await user.click(screen.getByRole('link', { name: 'Create an account' }));
    await user.type(await screen.findByLabelText('First name'), 'Sara');
    await user.type(field('Last name'), 'Khan');
    await user.type(field('Email address'), 'sara@example.com');
    await user.type(field('Password'), 'Passw0rd!');
    await user.type(field('Confirm password'), 'Passw0rd!{Enter}');
    await screen.findByRole('heading', { name: 'Sara Khan' });

    await act(async () => answerFirst({ token: 'first', user: ALI }));
    expect(screen.getByRole('heading', { name: 'Sara Khan' })).toBeInTheDocument();
    expect(localStorage.getItem(TOKEN_KEY)).toBe('second');
  });

  it('can show and hide the password', async () => {
    const user = open('/login');
    await user.click(button('Show password'));
    expect(field('Password')).toHaveAttribute('type', 'text');
    await user.click(button('Hide password'));
    expect(field('Password')).toHaveAttribute('type', 'password');
  });
});

describe('registration', () => {
  const fill = async (user, values) => {
    for (const [label, value] of Object.entries(values)) await user.type(field(label), value);
    await user.click(button('Create account'));
  };
  const required = {
    'First name': 'Ali',
    'Last name': 'Khan',
    Password: 'Passw0rd!',
    'Confirm password': 'Passw0rd!',
  };

  it('opens from the login screen without its errors', async () => {
    const user = open('/login');
    await user.click(button('Sign in'));
    await user.click(screen.getByRole('link', { name: 'Create an account' }));
    expect(await screen.findByRole('form', { name: 'Create account' })).toBeInTheDocument();
    expect(field('Password')).toBeValid();
  });

  it('registers with only a phone number and signs the user in', async () => {
    authApi.register.mockResolvedValue({ token: 'new-token', user: ALI });
    const user = open('/register');
    await fill(user, { ...required, 'Phone number': '+92 300 1234567' });

    expect(await profile()).toBeInTheDocument();
    expect(authApi.register).toHaveBeenCalledWith({
      firstName: 'Ali',
      lastName: 'Khan',
      email: undefined,
      phone: '+92 300 1234567',
      password: 'Passw0rd!',
    });
  });

  it('tells screen readers which fields are required', () => {
    open('/register');
    Object.keys(required).forEach((label) => expect(field(label)).toBeRequired());
    expect(field('Email address')).not.toBeRequired();
    expect(field('Phone number')).not.toBeRequired();
  });

  it('needs an email address or a phone number', async () => {
    const user = open('/register');
    await fill(user, required);
    expect(field('Email address')).toHaveAccessibleDescription('Enter an email address or a phone number');
    expect(authApi.register).not.toHaveBeenCalled();
  });

  it('puts validation errors from the API next to their fields', async () => {
    authApi.register.mockRejectedValue(
      apiError(400, {
        message: 'Validation failed',
        fieldErrors: { email: 'Email address is not valid', phoneValid: 'Phone number is not valid' },
      }),
    );
    const user = open('/register');
    await fill(user, { ...required, 'Email address': 'ali@example.com' });

    await waitFor(() => expect(field('Email address')).toHaveAccessibleDescription('Email address is not valid'));
    expect(field('Phone number')).toHaveAccessibleDescription('Phone number is not valid');
    expect(field('Email address')).toHaveFocus();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('shows an API error that belongs to no field above the form', async () => {
    authApi.register.mockRejectedValue(apiError(409, { message: 'An account is already registered' }));
    const user = open('/register');
    await fill(user, { ...required, 'Email address': 'ali@example.com' });
    expect(await screen.findByRole('alert')).toHaveTextContent('An account is already registered');
  });
});

describe('profile', () => {
  it('shows the account and logs out', async () => {
    const user = open('/profile', { signedIn: true });
    await profile();
    expect(screen.getByText('ali@example.com')).toBeInTheDocument();
    expect(screen.getByText('Not added')).toBeInTheDocument();
    expect(screen.getByText(/Member since .*2026/)).toBeInTheDocument();

    await user.click(button('Log out'));
    expect(await screen.findByRole('form', { name: 'Sign in' })).toBeInTheDocument();
    expect(localStorage.getItem(TOKEN_KEY)).toBeNull();
  });
});

describe('change password', () => {
  const openDialog = async () => {
    const user = open('/profile', { signedIn: true });
    await profile();
    await user.click(button('Change password'));
    return { user, dialog: within(screen.getByRole('dialog', { name: 'Change password' })) };
  };
  const submit = async (user, dialog, current = 'OldPassw0rd', next = 'NewPassw0rd', repeated = next) => {
    await user.type(dialog.getByLabelText('Current password'), current);
    await user.type(dialog.getByLabelText('New password'), next);
    await user.type(dialog.getByLabelText('Confirm new password'), repeated);
    await user.click(dialog.getByRole('button', { name: 'Reset password' }));
  };

  it('closes with Cancel without calling the API', async () => {
    const { user, dialog } = await openDialog();
    await user.click(dialog.getByRole('button', { name: 'Cancel' }));
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(usersApi.changePassword).not.toHaveBeenCalled();
  });

  it('changes the password, closes and confirms it', async () => {
    usersApi.changePassword.mockResolvedValue();
    const { user, dialog } = await openDialog();
    await submit(user, dialog);
    expect(await screen.findByText(/Your password was changed/)).toBeInTheDocument();
    expect(usersApi.changePassword).toHaveBeenCalledWith('OldPassw0rd', 'NewPassw0rd');
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('stays open when the repeated password differs', async () => {
    const { user, dialog } = await openDialog();
    await submit(user, dialog, 'OldPassw0rd', 'NewPassw0rd', 'Other1234');
    expect(dialog.getByLabelText('Confirm new password')).toHaveAccessibleDescription('The passwords do not match');
    expect(usersApi.changePassword).not.toHaveBeenCalled();
  });

  it('stays open and keeps the values while the request runs', async () => {
    let fail;
    usersApi.changePassword.mockReturnValue(new Promise((_, reject) => (fail = reject)));
    const { user, dialog } = await openDialog();
    await submit(user, dialog);
    await user.type(dialog.getByLabelText('Current password'), 'edited');
    expect(dialog.getByLabelText('Current password')).toHaveValue('OldPassw0rd');

    const element = screen.getByRole('dialog');
    expect(element).toHaveAttribute('closedby', 'none');
    act(() => {
      element.close();
      element.dispatchEvent(new Event('close'));
    });
    expect(screen.getByRole('dialog')).toHaveAttribute('open');

    await act(async () => fail(apiError(400, { message: 'Current password is incorrect' })));
    expect(dialog.getByLabelText('Current password')).toHaveAccessibleDescription('Current password is incorrect');
    expect(element).not.toHaveAttribute('closedby');
  });

  it('shows a wrong current password at its field', async () => {
    usersApi.changePassword.mockRejectedValue(apiError(400, { message: 'Current password is incorrect' }));
    const { user, dialog } = await openDialog();
    await submit(user, dialog);
    await waitFor(() =>
      expect(dialog.getByLabelText('Current password')).toHaveAccessibleDescription('Current password is incorrect'),
    );
    expect(dialog.getByLabelText('Current password')).toHaveFocus();
  });
});
