
import { useState } from "react";
import { Link } from "react-router-dom";
import {
  Mail,
  ArrowLeft,
  ShieldCheck,
  CheckCircle2,
  ArrowRight,
  LoaderCircle,
} from "lucide-react";
import toast from "react-hot-toast";
import api from "../services/api";

export default function ForgotPassword() {
  const [email, setEmail] = useState("");
  const [loading, setLoading] = useState(false);
  const [submitted, setSubmitted] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();

    if (!email.trim()) {
      toast.error("Please enter your email address");
      return;
    }

    setLoading(true);

    try {
      const response = await api.post("/auth/forgot-password", {
        email: email.trim(),
      });

      setSubmitted(true);

      toast.success(
        response.data?.message ||
          "If your account is eligible, a reset link will be sent."
      );
    } catch (error) {
      toast.error(
        error.response?.data?.message ||
          "Unable to process your request. Please try again."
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
              {submitted ? (
                <CheckCircle2 size={32} />
              ) : (
                <Mail size={32} />
              )}
            </div>
          </div>

          {submitted ? (
            <div className="text-center">
              <h1 className="text-2xl font-bold tracking-tight text-slate-900">
                Check your inbox
              </h1>

              <p className="mt-3 text-sm leading-6 text-slate-500">
                If your email is registered with a password-enabled
                account, you will receive a password reset link.
              </p>

              <div className="mt-6 rounded-xl border border-blue-100 bg-blue-50 p-4 text-left">
                <div className="flex items-center gap-3">
                  <Mail size={21} className="shrink-0 text-blue-600" />

                  <div className="min-w-0">
                    <p className="text-xs font-semibold text-slate-500">
                      Email address
                    </p>
                    <p className="mt-1 break-all text-sm font-medium text-slate-800">
                      {email}
                    </p>
                  </div>
                </div>
              </div>

              <button
                type="button"
                onClick={() => setSubmitted(false)}
                className="mt-6 text-sm font-semibold text-blue-600 transition hover:text-indigo-700"
              >
                Try another email
              </button>
            </div>
          ) : (
            <>
              {/* Heading */}
              <div className="text-center">
                <h1 className="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">
                  Forgot your password?
                </h1>

                <p className="mx-auto mt-3 max-w-sm text-sm leading-6 text-slate-500">
                  Don't worry! It happens. Enter your registered email
                  and we'll help you get back into your account.
                </p>
              </div>

              {/* Form */}
              <form onSubmit={handleSubmit} className="mt-8">

                <label
                  htmlFor="forgot-email"
                  className="mb-2 block text-sm font-semibold text-slate-700"
                >
                  Email address
                </label>

                <div className="group relative">
                  <Mail
                    size={19}
                    className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-400 transition group-focus-within:text-blue-600"
                  />

                  <input
                    id="forgot-email"
                    type="email"
                    required
                    autoComplete="email"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder="you@example.com"
                    className="w-full rounded-xl border border-slate-200 bg-slate-50 py-3.5 pl-12 pr-4 text-sm text-slate-800 outline-none transition placeholder:text-slate-400 hover:border-slate-300 focus:border-blue-500 focus:bg-white focus:ring-4 focus:ring-blue-100"
                  />
                </div>

                <button
                  type="submit"
                  disabled={loading}
                  className="mt-6 flex w-full items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-blue-600 to-indigo-600 py-3.5 font-semibold text-white shadow-lg shadow-blue-200 transition-all duration-200 hover:-translate-y-0.5 hover:from-blue-700 hover:to-indigo-700 hover:shadow-xl disabled:cursor-not-allowed disabled:opacity-60 disabled:hover:translate-y-0"
                >
                  {loading ? (
                    <>
                      <LoaderCircle size={19} className="animate-spin" />
                      Sending reset link...
                    </>
                  ) : (
                    <>
                      Send reset link
                      <ArrowRight size={19} />
                    </>
                  )}
                </button>
              </form>

              <div className="mt-6 flex items-center justify-center gap-2 text-xs text-slate-400">
                <ShieldCheck size={16} className="text-emerald-500" />
                Secure password recovery
              </div>
            </>
          )}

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
