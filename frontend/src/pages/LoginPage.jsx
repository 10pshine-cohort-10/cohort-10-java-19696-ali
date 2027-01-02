import { Link } from 'react-router-dom';
import AuthLayout from '../components/AuthLayout.jsx';
import Button from '../components/Button.jsx';
import { PasswordField, TextField } from '../components/TextField.jsx';
import { useAuth } from '../context/AuthContext.jsx';
import useForm from '../utils/useForm.js';
import { validateLogin } from '../utils/validation.js';

const INITIAL_VALUES = { identifier: '', password: '' };

/** The guest route redirects to the home screen as soon as the session starts. */
export default function LoginPage() {
  const { login, expired } = useAuth();
  const { field, formError, submitting, formProps } = useForm({
    initialValues: INITIAL_VALUES,
    validate: validateLogin,
    onSubmit: ({ identifier, password }) => login(identifier.trim(), password),
  });

  return (
    <AuthLayout
      title="Sign in"
      heading="Welcome back"
      intro={
        <>
          New here? <Link to="/register">Create an account</Link>
        </>
      }
    >
      {expired && !formError && (
        <p className="message" role="status">
          Your session has expired. Sign in again to continue.
        </p>
      )}
      <form {...formProps} aria-label="Sign in">
        {formError && (
          <p className="message message-error" role="alert">
            {formError}
          </p>
        )}
        <TextField
          {...field('identifier')} aria-required
          label="Email address or phone number"
          autoComplete="username"
          autoCapitalize="none"
          spellCheck={false}
        />
        <PasswordField {...field('password')} aria-required label="Password" autoComplete="current-password" />
        <Button type="submit" variant="primary" loading={submitting}>
          Sign in
        </Button>
      </form>
    </AuthLayout>
  );
}
