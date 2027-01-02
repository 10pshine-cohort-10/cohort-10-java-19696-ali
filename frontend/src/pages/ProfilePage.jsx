import { KeyRound, LogOut } from 'lucide-react';
import { useState } from 'react';
import Button from '../components/Button.jsx';
import ChangePasswordDialog from '../components/ChangePasswordDialog.jsx';
import Portrait from '../components/Portrait.jsx';
import { useAuth } from '../context/AuthContext.jsx';
import { formatDate, fullName } from '../utils/format.js';

function Detail({ label, value }) {
  return (
    <div>
      <dt>{label}</dt>
      <dd>{value ?? <span className="muted">Not added</span>}</dd>
    </div>
  );
}

export default function ProfilePage() {
  const { user, logout } = useAuth();
  const [changingPassword, setChangingPassword] = useState(false);
  const [notice, setNotice] = useState('');
  const name = fullName(user);

  const openDialog = () => {
    setNotice('');
    setChangingPassword(true);
  };
  const handleChanged = () => {
    setChangingPassword(false);
    setNotice('Your password was changed. Use the new one next time you sign in.');
  };

  return (
    <>
      <title>Your profile - Contact Book</title>
      <div className="profile">
        <div className="profile-portrait">
          <Portrait name={name} />
        </div>
        <div className="glass">
          <header className="profile-head">
            <h1 dir="auto">{name}</h1>
            <p>Member since {formatDate(user.createdAt)}</p>
          </header>
          {/* Always present, so that screen readers announce the text when it appears. */}
          <div role="status">{notice && <p className="message">{notice}</p>}</div>
          <div className="sheet">
            <section aria-labelledby="details-title">
              <h2 id="details-title">Your details</h2>
              <dl>
                <Detail label="Email address" value={user.email} />
                <Detail label="Phone number" value={user.phone} />
              </dl>
            </section>
            <section aria-labelledby="security-title">
              <h2 id="security-title">Security</h2>
              <p className="muted">You sign in with {signInOptions(user)} and your password.</p>
              <div className="actions">
                <Button variant="primary" icon={KeyRound} onClick={openDialog}>
                  Change password
                </Button>
                <Button icon={LogOut} onClick={logout}>
                  Log out
                </Button>
              </div>
            </section>
          </div>
        </div>
      </div>

      {changingPassword && (
        <ChangePasswordDialog
          username={user.email ?? user.phone}
          onClose={() => setChangingPassword(false)}
          onChanged={handleChanged}
        />
      )}
    </>
  );
}

function signInOptions({ email, phone }) {
  if (email && phone) return 'your email address or phone number';
  return email ? 'your email address' : 'your phone number';
}
