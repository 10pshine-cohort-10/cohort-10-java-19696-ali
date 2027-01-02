import { Link } from 'react-router-dom';
import AuthLayout from '../components/AuthLayout.jsx';
import Button from '../components/Button.jsx';
import { PasswordField, TextField } from '../components/TextField.jsx';
import { useAuth } from '../context/AuthContext.jsx';
import { fullName } from '../utils/format.js';
import useForm from '../utils/useForm.js';
import { PASSWORD_RULE, validateRegistration } from '../utils/validation.js';

const INITIAL_VALUES = { firstName: '', lastName: '', email: '', phone: '', password: '', confirmPassword: '' };
const SERVER_FIELDS = { phoneValid: 'phone', passwordByteLengthValid: 'password' };

/** The guest route redirects to the home screen as soon as the session starts. */
export default function RegisterPage() {
  const { register } = useAuth();
  const { values, field, formError, submitting, formProps } = useForm({
    initialValues: INITIAL_VALUES,
    validate: validateRegistration,
    serverFields: SERVER_FIELDS,
    onSubmit: ({ firstName, lastName, email, phone, password }) =>
      register({
        firstName: firstName.trim(),
        lastName: lastName.trim(),
        email: email.trim() || undefined,
        phone: phone.trim() || undefined,
        password,
      }),
  });

  return (
    <AuthLayout
      title="Create account"
      heading="Join the book"
      name={fullName(values)}
      intro={
        <>
          Already have an account? <Link to="/login">Sign in</Link>
        </>
      }
    >
      <form {...formProps} aria-label="Create account">
        {formError && (
          <p className="message message-error" role="alert">
            {formError}
          </p>
        )}
        <div className="field-pair">
          <TextField {...field('firstName')} aria-required label="First name" autoComplete="given-name" dir="auto" />
          <TextField {...field('lastName')} aria-required label="Last name" autoComplete="family-name" dir="auto" />
        </div>
        <TextField
          {...field('email')}
          label="Email address"
          type="email"
          autoComplete="email"
          hint="Give an email address, a phone number, or both. You can sign in with either."
        />
        <TextField {...field('phone')} label="Phone number" type="tel" autoComplete="tel" />
        <PasswordField {...field('password')} aria-required label="Password" autoComplete="new-password" hint={PASSWORD_RULE} />
        <PasswordField {...field('confirmPassword')} aria-required label="Confirm password" autoComplete="new-password" />
        <Button type="submit" variant="primary" loading={submitting}>
          Create account
        </Button>
      </form>
    </AuthLayout>
  );
}
