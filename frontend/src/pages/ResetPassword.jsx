
import { useState } from "react";
import { Link, Navigate, useNavigate, useSearchParams } from "react-router-dom";
import {
  Lock,
  Eye,
  EyeOff,
  ShieldCheck,
  ArrowLeft,
  CheckCircle2,
  KeyRound,
  LoaderCircle,
  AlertCircle,
} from "lucide-react";
import toast from "react-hot-toast";
import api from "../services/api";

function FieldError({ message }) {
  if (!message) return null;

  return (
    <div className="mt-2 flex items-center gap-2 rounded-lg border border-rose-100 bg-rose-50 px-3 py-2 text-xs font-medium text-rose-600">
      <AlertCircle size={15} className="shrink-0" />
      <span>{message}</span>
    </div>
  );
}

export default function ResetPassword() {
  const [params] = useSearchParams();
  const navigate = useNavigate();

  const token = params.get("token");

  const [password, setPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);
  const [loading, setLoading] = useState(false);

  const [touched, setTouched] = useState({
    password: false,
    confirmPassword: false,
  });

  const [submitted, setSubmitted] = useState(false);
  const [serverError, setServerError] = useState("");

  // Do not allow opening the page without a reset token.
  if (!token) {
    return <Navigate to="/forgot-password" replace />;
  }

  const passwordError =
    password.length === 0
      ? "Please enter a new password"
      : password.length < 8
        ? "Password must contain at least 8 characters"
        : "";

  const confirmPasswordError =
    confirmPassword.length === 0
      ? "Please confirm your password"
      : password !== confirmPassword
        ? "Passwords do not match"
        : "";

  const showPasswordError =
    (touched.password || submitted) && passwordError;

  const showConfirmPasswordError =
    (touched.confirmPassword || submitted) && confirmPasswordError;

  const inputClass = (hasError) =>
    `w-full rounded-xl border bg-slate-50 py-3.5 pl-12 pr-12 text-sm text-slate-800 outline-none transition placeholder:text-slate-400 hover:border-slate-300 focus:bg-white focus:ring-4 ${
      hasError
        ? "border-rose-300 focus:border-rose-400 focus:ring-rose-100"
        : "border-slate-200 focus:border-blue-500 focus:ring-blue-100"
    }`;

  const handleSubmit = async (e) => {
    e.preventDefault();

    setSubmitted(true);
    setServerError("");

    if (passwordError || confirmPasswordError) {
      return;
    }

    setLoading(true);

    try {
      await api.post("/auth/reset-password", {
        token,
        newPassword: password,
      });

      toast.success("Password reset successfully!");
      navigate("/login", { replace: true });
    } catch (error) {
      setServerError(
        error.response?.data?.message ||
          error.response?.data?.error ||
          "Your reset link is invalid or expired. Please request a new one."
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="flex min-h-full items-center justify-center bg-gradient-to-br from-slate-50 via-blue-50/60 to-indigo-50 px-4 py-10">
      <div className="w-full max-w-md">
        <div className="rounded-3xl border border-white bg-white p-7 shadow-xl shadow-slate-200/70 sm:p-9">

          {/* Icon */}
          <div className="mb-7 flex justify-center">
            <div className="flex h-16 w-16 items-center justify-center rounded-2xl bg-gradient-to-br from-blue-500 to-indigo-600 text-white shadow-lg shadow-blue-200">
              <KeyRound size={32} />
            </div>
          </div>

          {/* Heading */}
          <div className="text-center">
            <h1 className="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">
              Create a new password
            </h1>

            <p className="mx-auto mt-3 max-w-sm text-sm leading-6 text-slate-500">
              Choose a strong password to secure your account.
              Make sure it's something you can remember.
            </p>
          </div>

          <form onSubmit={handleSubmit} className="mt-8" noValidate>

            {/* Backend error */}
            {serverError && (
              <div className="mb-6 flex gap-3 rounded-xl border border-rose-200 bg-rose-50 p-4">
                <AlertCircle
                  size={20}
                  className="mt-0.5 shrink-0 text-rose-600"
                />

                <div>
                  <p className="text-sm font-semibold text-rose-700">
                    Password reset failed
                  </p>

                  <p className="mt-1 text-sm leading-5 text-rose-600">
                    {serverError}
                  </p>

                  <Link
                    to="/forgot-password"
                    className="mt-2 inline-block text-sm font-semibold text-rose-700 underline underline-offset-2 hover:text-rose-900"
                  >
                    Request a new reset link
                  </Link>
                </div>
              </div>
            )}

            {/* New password */}
            <div className="mb-5">
              <label
                htmlFor="new-password"
                className="mb-2 block text-sm font-semibold text-slate-700"
              >
                New password
              </label>

              <div className="group relative">
                <Lock
                  size={19}
                  className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-400 transition group-focus-within:text-blue-600"
                />

                <input
                  id="new-password"
                  type={showPassword ? "text" : "password"}
                  autoComplete="new-password"
                  value={password}
                  onChange={(e) => {
                    setPassword(e.target.value);
                    setServerError("");
                  }}
                  onBlur={() =>
                    setTouched((prev) => ({ ...prev, password: true }))
                  }
                  placeholder="Enter new password"
                  aria-invalid={Boolean(showPasswordError)}
                  className={inputClass(Boolean(showPasswordError))}
                />

                <button
                  type="button"
                  onClick={() => setShowPassword(!showPassword)}
                  className="absolute right-4 top-1/2 -translate-y-1/2 text-slate-400 transition hover:text-blue-600"
                  aria-label={showPassword ? "Hide password" : "Show password"}
                >
                  {showPassword ? <EyeOff size={19} /> : <Eye size={19} />}
                </button>
              </div>

              <FieldError message={showPasswordError} />

              {!showPasswordError && (
                <p className="mt-2 text-xs text-slate-400">
                  Minimum 8 characters.
                </p>
              )}
            </div>

            {/* Confirm password */}
            <div className="mb-6">
              <label
                htmlFor="confirm-password"
                className="mb-2 block text-sm font-semibold text-slate-700"
              >
                Confirm new password
              </label>

              <div className="group relative">
                <Lock
                  size={19}
                  className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-400 transition group-focus-within:text-blue-600"
                />

                <input
                  id="confirm-password"
                  type={showConfirmPassword ? "text" : "password"}
                  autoComplete="new-password"
                  value={confirmPassword}
                  onChange={(e) => {
                    setConfirmPassword(e.target.value);
                    setServerError("");
                  }}
                  onBlur={() =>
                    setTouched((prev) => ({
                      ...prev,
                      confirmPassword: true,
                    }))
                  }
                  placeholder="Confirm new password"
                  aria-invalid={Boolean(showConfirmPasswordError)}
                  className={inputClass(Boolean(showConfirmPasswordError))}
                />

                <button
                  type="button"
                  onClick={() =>
                    setShowConfirmPassword(!showConfirmPassword)
                  }
                  className="absolute right-4 top-1/2 -translate-y-1/2 text-slate-400 transition hover:text-blue-600"
                  aria-label={
                    showConfirmPassword ? "Hide password" : "Show password"
                  }
                >
                  {showConfirmPassword ? (
                    <EyeOff size={19} />
                  ) : (
                    <Eye size={19} />
                  )}
                </button>
              </div>

              <FieldError message={showConfirmPasswordError} />

              {confirmPassword &&
                !confirmPasswordError &&
                (touched.confirmPassword || submitted) && (
                  <div className="mt-2 flex items-center gap-2 rounded-lg border border-emerald-100 bg-emerald-50 px-3 py-2 text-xs font-medium text-emerald-700">
                    <CheckCircle2 size={15} />
                    Passwords match
                  </div>
                )}
            </div>

            {/* Submit */}
            <button
              type="submit"
              disabled={loading}
              className="flex w-full items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-blue-600 to-indigo-600 py-3.5 font-semibold text-white shadow-lg shadow-blue-200 transition-all duration-200 hover:-translate-y-0.5 hover:from-blue-700 hover:to-indigo-700 hover:shadow-xl disabled:cursor-not-allowed disabled:opacity-60 disabled:hover:translate-y-0"
            >
              {loading ? (
                <>
                  <LoaderCircle size={19} className="animate-spin" />
                  Updating password...
                </>
              ) : (
                <>
                  <Lock size={18} />
                  Reset password
                </>
              )}
            </button>
          </form>

          {/* Security note */}
          <div className="mt-6 flex items-center justify-center gap-2 text-xs text-slate-400">
            <ShieldCheck size={16} className="text-emerald-500" />
            Your password is securely encrypted
          </div>

          {/* Back to login */}
          <div className="mt-7 border-t border-slate-100 pt-6">
            <Link
              to="/login"
              className="group flex items-center justify-center gap-2 text-sm font-semibold text-slate-500 transition hover:text-blue-600"
            >
              <ArrowLeft
                size={17}
                className="transition-transform group-hover:-translate-x-1"
              />
              Back to login
            </Link>
          </div>

        </div>
      </div>
    </div>
  );
}
