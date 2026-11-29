
import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import {
  UserPlus,
  User,
  Mail,
  Lock,
  Eye,
  EyeOff,
  Link2,
  CheckCircle2,
  AlertCircle
} from "lucide-react";
import toast from "react-hot-toast";

import api from "../services/api";
import { useAuth } from "../context/useAuth";
import GitHubLogo from "../components/GitHubLogo";

function GoogleLogo() {
  return (
    <svg viewBox="0 0 48 48" width="25" height="25" aria-hidden="true">
      <path fill="#4285F4" d="M43.6 24.5c0-1.4-.1-2.8-.4-4.1H24v7.8h11a9.4 9.4 0 0 1-4.1 6.2v5.1h6.6c3.9-3.6 6.1-8.8 6.1-15Z"/>
      <path fill="#34A853" d="M24 44c5.5 0 10.1-1.8 13.5-4.9l-6.6-5.1c-1.8 1.2-4.1 2-6.9 2-5.3 0-9.8-3.6-11.4-8.4H5.8v5.3A20 20 0 0 0 24 44Z"/>
      <path fill="#FBBC05" d="M12.6 27.6a12 12 0 0 1 0-7.2v-5.3H5.8a20 20 0 0 0 0 17.8l6.8-5.3Z"/>
      <path fill="#EA4335" d="M24 12c3 0 5.7 1 7.8 3.1l5.8-5.8C34.1 6 29.5 4 24 4A20 20 0 0 0 5.8 15.1l6.8 5.3C14.2 15.6 18.7 12 24 12Z"/>
    </svg>
  );
}

function FieldError({ message }) {
  if (!message) return null;

  return (
    <div className="mt-2 flex items-start gap-2 rounded-lg border border-rose-200 bg-gradient-to-r from-rose-50 to-red-50 px-3 py-2 shadow-sm animate-[fadeIn_0.2s_ease-out]">
      <AlertCircle
        size={15}
        className="mt-0.5 shrink-0 text-rose-500"
      />
      <p className="text-xs font-medium leading-5 text-rose-700">
        {message}
      </p>
    </div>
  );
}

function Register() {
  const navigate = useNavigate();
  const { login } = useAuth();

  const [name, setName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");

  const [showPassword, setShowPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);

  const [errors, setErrors] = useState({});
  const [loading, setLoading] = useState(false);

  // Field validation messages disappear automatically after 3 seconds.
  useEffect(() => {
    if (Object.keys(errors).length === 0) return;
    const timer = setTimeout(() => setErrors({}), 3000);
    return () => clearTimeout(timer);
  }, [errors]);

  const validateForm = () => {
    const newErrors = {};

    if (!name.trim()) {
      newErrors.name = "Name is required";
    } else if (name.trim().length < 2) {
      newErrors.name = "Name must contain at least 2 characters";
    }

    const emailPattern = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

    if (!email.trim()) {
      newErrors.email = "Email is required";
    } else if (!emailPattern.test(email.trim())) {
      newErrors.email = "Please enter a valid email address";
    }

    if (!password) {
      newErrors.password = "Password is required";
    } else if (password.length < 8) {
      newErrors.password = "Password must contain at least 8 characters";
    }

    if (!confirmPassword) {
      newErrors.confirmPassword = "Please confirm your password";
    } else if (password !== confirmPassword) {
      newErrors.confirmPassword = "Passwords do not match";
    }

    setErrors(newErrors);

    if (Object.keys(newErrors).length > 0) {
      toast.error("Please correct the highlighted fields", { duration: 3000 });
      return false;
    }

    return true;
  };

  const handleRegister = async (e) => {
    e.preventDefault();

    if (!validateForm()) return;

    setLoading(true);

    try {
      const response = await api.post("/auth/register", {
        name: name.trim(),
        email: email.trim(),
        password,
      });

      const token = response.data.token;

      if (!token) {
        throw new Error(
          "Registration succeeded, but no JWT token was returned."
        );
      }

      login(token);
      toast.success("Account created successfully!", { duration: 3000 });
      navigate("/dashboard");
    } catch (err) {
      const message =
        err.response?.data?.message ||
        err.response?.data?.error ||
        err.message ||
        "Registration failed";

      toast.error(message, { duration: 3000 });
    } finally {
      setLoading(false);
    }
  };

  const backendUrl =
    import.meta.env.VITE_BACKEND_BASE_URL || "http://localhost:8080";

  const handleSocialLogin = (provider) => {
    window.location.assign(
      `${backendUrl}/oauth2/authorization/${provider}`
    );
  };

  const inputClass = (field) =>
    `w-full rounded-xl border ${
      errors[field]
        ? "border-rose-300 bg-rose-50/40 focus:border-rose-400 focus:ring-rose-100"
        : "border-slate-200 focus:border-blue-500 focus:ring-blue-100"
    } bg-slate-50 px-4 py-3 pl-11 text-slate-800 outline-none transition focus:bg-white focus:ring-4`;

  return (
    <div className="min-h-full bg-slate-50 flex items-center justify-center px-5 py-8">
      <div className="w-full max-w-md">
        <div className="bg-white border border-slate-200 shadow-xl shadow-slate-200/60 rounded-2xl p-7 sm:p-8">

          <div className="text-center mb-7">
            <div className="mx-auto mb-4 flex items-center justify-center w-14 h-14 rounded-2xl bg-blue-600 shadow-lg shadow-blue-200">
              <Link2 size={29} className="text-white" />
            </div>

            <h1 className="text-3xl font-bold text-slate-900">
              Create Account
            </h1>

            <p className="text-slate-500 mt-2">
              Start managing your short links
            </p>
          </div>

          <form onSubmit={handleRegister} noValidate>
            <div className="mb-4">
              <label className="block text-sm font-semibold text-slate-700 mb-2">
                Full Name
              </label>

              <div className="relative">
                <User
                  size={18}
                  className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-400"
                />

                <input
                  type="text"
                  value={name}
                  onChange={(e) => {
                    setName(e.target.value);
                    setErrors((prev) => ({ ...prev, name: "" }));
                  }}
                  placeholder="Enter your name"
                  className={inputClass("name")}
                />
              </div>

              <FieldError message={errors.name} />
            </div>

            <div className="mb-4">
              <label className="block text-sm font-semibold text-slate-700 mb-2">
                Email Address
              </label>

              <div className="relative">
                <Mail
                  size={18}
                  className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-400"
                />

                <input
                  type="email"
                  value={email}
                  onChange={(e) => {
                    setEmail(e.target.value);
                    setErrors((prev) => ({ ...prev, email: "" }));
                  }}
                  placeholder="you@example.com"
                  className={inputClass("email")}
                />
              </div>

              <FieldError message={errors.email} />
            </div>

            <div className="mb-4">
              <label className="block text-sm font-semibold text-slate-700 mb-2">
                Password
              </label>

              <div className="relative">
                <Lock
                  size={18}
                  className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-400"
                />

                <input
                  type={showPassword ? "text" : "password"}
                  value={password}
                  onChange={(e) => {
                    setPassword(e.target.value);
                    setErrors((prev) => ({ ...prev, password: "" }));
                  }}
                  placeholder="At least 8 characters"
                  className={`${inputClass("password")} pr-12`}
                />

                <button
                  type="button"
                  onClick={() => setShowPassword(!showPassword)}
                  className="absolute right-4 top-1/2 -translate-y-1/2 text-slate-400 hover:text-blue-600"
                  aria-label={showPassword ? "Hide password" : "Show password"}
                >
                  {showPassword ? <EyeOff size={18} /> : <Eye size={18} />}
                </button>
              </div>

              <FieldError message={errors.password} />

              <p className="text-xs text-slate-400 mt-1.5">
                Use at least 8 characters.
              </p>
            </div>

            <div className="mb-6">
              <label className="block text-sm font-semibold text-slate-700 mb-2">
                Confirm Password
              </label>

              <div className="relative">
                <Lock
                  size={18}
                  className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-400"
                />

                <input
                  type={showConfirmPassword ? "text" : "password"}
                  value={confirmPassword}
                  onChange={(e) => {
                    setConfirmPassword(e.target.value);
                    setErrors((prev) => ({
                      ...prev,
                      confirmPassword: "",
                    }));
                  }}
                  placeholder="Re-enter your password"
                  className={`${inputClass("confirmPassword")} pr-12`}
                />

                <button
                  type="button"
                  onClick={() =>
                    setShowConfirmPassword(!showConfirmPassword)
                  }
                  className="absolute right-4 top-1/2 -translate-y-1/2 text-slate-400 hover:text-blue-600"
                  aria-label={
                    showConfirmPassword ? "Hide password" : "Show password"
                  }
                >
                  {showConfirmPassword ? (
                    <EyeOff size={18} />
                  ) : (
                    <Eye size={18} />
                  )}
                </button>
              </div>

              <FieldError message={errors.confirmPassword} />
            </div>

            <button
              type="submit"
              disabled={loading}
              className="w-full bg-blue-600 hover:bg-blue-700 active:scale-[0.99] disabled:opacity-60 disabled:cursor-not-allowed text-white font-semibold py-3.5 rounded-xl flex items-center justify-center gap-2 shadow-md shadow-blue-200 transition-all"
            >
              {loading ? (
                "Creating account..."
              ) : (
                <>
                  <UserPlus size={19} />
                  Create Account
                </>
              )}
            </button>
          </form>

          {/* Social Registration */}
          <div className="mt-7">
            <div className="relative mb-5">
              <div className="absolute inset-0 flex items-center">
                <div className="w-full border-t border-slate-200" />
              </div>

              <div className="relative flex justify-center text-xs">
                <span className="bg-white px-3 text-slate-400">
                  OR SIGN UP WITH
                </span>
              </div>
            </div>

            <div className="flex justify-center gap-5">
              <button
                type="button"
                onClick={() => handleSocialLogin("google")}
                aria-label="Sign up with Google"
                title="Sign up with Google"
                className="flex h-14 w-14 items-center justify-center rounded-2xl border border-slate-200 bg-white shadow-sm transition-all duration-200 hover:-translate-y-1 hover:border-blue-200 hover:shadow-lg hover:shadow-blue-100 focus:outline-none focus:ring-4 focus:ring-blue-100"
              >
                <GoogleLogo />
              </button>

              <button
                type="button"
                onClick={() => handleSocialLogin("github")}
                aria-label="Sign up with GitHub"
                title="Sign up with GitHub"
                className="flex h-14 w-14 items-center justify-center rounded-2xl border border-slate-200 bg-slate-900 text-white shadow-sm transition-all duration-200 hover:-translate-y-1 hover:bg-slate-800 hover:shadow-lg hover:shadow-slate-300 focus:outline-none focus:ring-4 focus:ring-slate-200"
              >
                <GitHubLogo />
              </button>
            </div>
          </div>

          <p className="text-center text-sm text-slate-500 mt-6">
            Already have an account?{" "}
            <Link
              to="/login"
              className="text-blue-600 font-semibold hover:text-blue-700 hover:underline"
            >
              Login
            </Link>
          </p>
        </div>

        <div className="flex items-center justify-center gap-2 mt-5 text-xs text-slate-400">
          <CheckCircle2 size={15} />
          Your account details are securely protected.
        </div>
      </div>
    </div>
  );
}

export default Register;
