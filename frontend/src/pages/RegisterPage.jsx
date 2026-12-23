import { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

const INITIAL_FORM = {
  fullName: '',
  email: '',
  phone: '',
  department: '',
  academicYear: '1',
  username: '',
  password: '',
  confirmPassword: '',
  role: 'STUDENT',
};

export default function RegisterPage() {
  const { register, isAuthenticated } = useAuth();
  const navigate = useNavigate();

  const [form, setForm] = useState(INITIAL_FORM);
  const [errors, setErrors] = useState({});
  const [apiError, setApiError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  if (isAuthenticated) {
    return <Navigate to="/dashboard" replace />;
  }

  function updateField(field, value) {
    setForm((prev) => ({ ...prev, [field]: value }));
    if (errors[field]) {
      setErrors((prev) => ({ ...prev, [field]: '' }));
    }
  }

  function validate() {
    const next = {};
    if (form.fullName.trim().length < 2) {
      next.fullName = 'Full name must be at least 2 characters.';
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim())) {
      next.email = 'Please enter a valid email address.';
    }
    if (!/^\d{10}$/.test(form.phone.trim())) {
      next.phone = 'Phone number must be exactly 10 digits.';
    }
    if (!/^[A-Za-z0-9_]{4,50}$/.test(form.username.trim())) {
      next.username = 'Username must be 4–50 characters (letters, numbers, underscore).';
    }
    if (form.password.length < 8) {
      next.password = 'Password must be at least 8 characters long.';
    }
    if (form.password !== form.confirmPassword) {
      next.confirmPassword = 'Passwords do not match.';
    }
    if (form.role === 'STUDENT' && form.academicYear) {
      const yr = Number(form.academicYear);
      if (Number.isNaN(yr) || yr < 1 || yr > 5) {
        next.academicYear = 'Academic year must be between 1 and 5.';
      }
    }
    setErrors(next);
    return Object.keys(next).length === 0;
  }

  async function handleSubmit(e) {
    e.preventDefault();
    setApiError('');
    if (!validate()) return;

    setSubmitting(true);
    try {
      const payload = {
        fullName: form.fullName.trim(),
        email: form.email.trim(),
        phone: form.phone.trim(),
        department: form.department.trim() || null,
        academicYear: form.role === 'STUDENT' && form.academicYear ? Number(form.academicYear) : null,
        username: form.username.trim(),
        password: form.password,
        role: form.role,
      };
      await register(payload);
      navigate('/dashboard');
    } catch (err) {
      const data = err.response?.data;
      if (data?.fieldErrors && Object.keys(data.fieldErrors).length > 0) {
        setErrors(data.fieldErrors);
      }
      setApiError(data?.message || 'Registration failed. Please check your details and try again.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <main className="page-container auth-layout">
      <section className="card auth-card auth-card-wide">
        <span className="badge">New Campus Account</span>
        <h1>Register</h1>
        <p className="muted">
          Students and faculty may self-register. Administrator accounts are provisioned
          separately through controlled administration.
        </p>

        {apiError && (
          <div className="alert alert-error" role="alert">
            {apiError}
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate>
          <div className="form-grid">
            <div className="form-group">
              <label htmlFor="reg-fullName">Full Name</label>
              <input
                id="reg-fullName"
                type="text"
                value={form.fullName}
                onChange={(e) => updateField('fullName', e.target.value)}
                placeholder="e.g. Priya Sharma"
                className={errors.fullName ? 'input-error' : ''}
              />
              {errors.fullName && <span className="field-error">{errors.fullName}</span>}
            </div>

            <div className="form-group">
              <label htmlFor="reg-role">Account Role</label>
              <select
                id="reg-role"
                value={form.role}
                onChange={(e) => updateField('role', e.target.value)}
              >
                <option value="STUDENT">Student</option>
                <option value="FACULTY">Faculty</option>
              </select>
            </div>

            <div className="form-group">
              <label htmlFor="reg-email">Campus Email</label>
              <input
                id="reg-email"
                type="email"
                value={form.email}
                onChange={(e) => updateField('email', e.target.value)}
                placeholder="priya@campus.edu"
                className={errors.email ? 'input-error' : ''}
              />
              {errors.email && <span className="field-error">{errors.email}</span>}
            </div>

            <div className="form-group">
              <label htmlFor="reg-phone">Phone (10 digits)</label>
              <input
                id="reg-phone"
                type="tel"
                value={form.phone}
                onChange={(e) => updateField('phone', e.target.value)}
                placeholder="9876543210"
                className={errors.phone ? 'input-error' : ''}
              />
              {errors.phone && <span className="field-error">{errors.phone}</span>}
            </div>

            <div className="form-group">
              <label htmlFor="reg-department">Department (optional)</label>
              <input
                id="reg-department"
                type="text"
                value={form.department}
                onChange={(e) => updateField('department', e.target.value)}
                placeholder="e.g. Computer Science"
              />
            </div>

            {form.role === 'STUDENT' && (
              <div className="form-group">
                <label htmlFor="reg-year">Academic Year</label>
                <select
                  id="reg-year"
                  value={form.academicYear}
                  onChange={(e) => updateField('academicYear', e.target.value)}
                >
                  <option value="1">1st Year</option>
                  <option value="2">2nd Year</option>
                  <option value="3">3rd Year</option>
                  <option value="4">4th Year</option>
                  <option value="5">5th Year</option>
                </select>
                {errors.academicYear && <span className="field-error">{errors.academicYear}</span>}
              </div>
            )}

            <div className="form-group">
              <label htmlFor="reg-username">Username</label>
              <input
                id="reg-username"
                type="text"
                autoComplete="username"
                value={form.username}
                onChange={(e) => updateField('username', e.target.value)}
                placeholder="priya_s"
                className={errors.username ? 'input-error' : ''}
              />
              {errors.username && <span className="field-error">{errors.username}</span>}
            </div>

            <div className="form-group">
              <label htmlFor="reg-password">Password (min 8 chars)</label>
              <input
                id="reg-password"
                type="password"
                autoComplete="new-password"
                value={form.password}
                onChange={(e) => updateField('password', e.target.value)}
                placeholder="Choose a strong password"
                className={errors.password ? 'input-error' : ''}
              />
              {errors.password && <span className="field-error">{errors.password}</span>}
            </div>

            <div className="form-group">
              <label htmlFor="reg-confirm">Confirm Password</label>
              <input
                id="reg-confirm"
                type="password"
                autoComplete="new-password"
                value={form.confirmPassword}
                onChange={(e) => updateField('confirmPassword', e.target.value)}
                placeholder="Re-enter your password"
                className={errors.confirmPassword ? 'input-error' : ''}
              />
              {errors.confirmPassword && <span className="field-error">{errors.confirmPassword}</span>}
            </div>
          </div>

          <button type="submit" className="btn btn-primary btn-full" disabled={submitting}>
            {submitting ? 'Creating account…' : 'Create Account'}
          </button>
        </form>

        <p className="auth-footer">
          Already have an account? <Link to="/login">Sign in</Link>
        </p>
      </section>
    </main>
  );
}
