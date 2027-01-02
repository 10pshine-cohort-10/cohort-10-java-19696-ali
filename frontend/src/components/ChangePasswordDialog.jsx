import { changePassword } from '../api/users.js';
import useForm from '../utils/useForm.js';
import { PASSWORD_RULE, validatePasswordChange } from '../utils/validation.js';
import Button from './Button.jsx';
import Dialog from './Dialog.jsx';
import { PasswordField } from './TextField.jsx';

const INITIAL_VALUES = { currentPassword: '', newPassword: '', confirmPassword: '' };
const SERVER_FIELDS = {
  'Current password is incorrect': 'currentPassword',
  passwordByteLengthValid: 'newPassword',
};

/** `username` tells password managers which saved login to update. */
export default function ChangePasswordDialog({ username, onClose, onChanged }) {
  const { field, formError, submitting, formProps } = useForm({
    initialValues: INITIAL_VALUES,
    validate: validatePasswordChange,
    serverFields: SERVER_FIELDS,
    onSubmit: async ({ currentPassword, newPassword }) => {
      await changePassword(currentPassword, newPassword);
      onChanged();
    },
  });

  return (
    <Dialog title="Change password" onClose={onClose} busy={submitting}>
      <form {...formProps}>
        {formError && (
          <p className="message message-error" role="alert">
            {formError}
          </p>
        )}
        <input type="text" name="username" autoComplete="username" value={username} readOnly hidden />
        <PasswordField {...field('currentPassword')} aria-required label="Current password" autoComplete="current-password" />
        <PasswordField
          {...field('newPassword')} aria-required
          label="New password"
          autoComplete="new-password"
          hint={PASSWORD_RULE}
        />
        <PasswordField {...field('confirmPassword')} aria-required label="Confirm new password" autoComplete="new-password" />
        <div className="actions actions-end">
          <Button onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button type="submit" variant="primary" loading={submitting}>
            Reset password
          </Button>
        </div>
      </form>
    </Dialog>
  );
}
