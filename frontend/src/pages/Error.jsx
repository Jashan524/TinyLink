
import { Link, useSearchParams } from "react-router-dom";
import {
  AlertTriangle,
  ArrowLeft,
  Home,
  RefreshCw,
  ShieldAlert,
} from "lucide-react";

export default function Error({ error, resetErrorBoundary }) {
  const [params] = useSearchParams();

  const status = params.get("status");
  const message = params.get("message");

  const isNotFound = status === "404";
  const isOAuthError = params.get("type") === "oauth";

  const title = isNotFound
    ? "Page not found"
    : isOAuthError
      ? "Authentication failed"
      : "Something went wrong";

  const description = isNotFound
    ? "The page you're looking for doesn't exist or may have been moved."
    : isOAuthError
      ? message || "We couldn't complete your login. Please try again."
      : error?.message ||
        message ||
        "An unexpected error occurred. Please try again.";

  return (
    <main className="flex min-h-full items-center justify-center bg-gradient-to-br from-slate-50 via-blue-50/60 to-indigo-50 px-4 py-12">

      <div className="w-full max-w-lg rounded-3xl border border-white bg-white p-8 text-center shadow-xl shadow-slate-200/70 sm:p-10">

        {/* Error Icon */}
        <div className="mx-auto flex h-20 w-20 items-center justify-center rounded-3xl bg-gradient-to-br from-blue-500 to-indigo-600 text-white shadow-lg shadow-blue-200">
          {isNotFound ? (
            <ShieldAlert size={38} />
          ) : (
            <AlertTriangle size={38} />
          )}
        </div>

        {/* Error Code */}
        <p className="mt-7 text-sm font-bold uppercase tracking-[0.2em] text-blue-600">
          {isNotFound ? "Error 404" : isOAuthError ? "Login Error" : "Error"}
        </p>

        {/* Heading */}
        <h1 className="mt-3 text-3xl font-extrabold tracking-tight text-slate-900 sm:text-4xl">
          {title}
        </h1>

        {/* Description */}
        <p className="mx-auto mt-4 max-w-sm text-sm leading-7 text-slate-500">
          {description}
        </p>

        {/* Actions */}
        <div className="mt-8 flex flex-col gap-3 sm:flex-row">

          <Link
            to="/"
            className="flex flex-1 items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-blue-600 to-indigo-600 px-5 py-3.5 font-semibold text-white shadow-lg shadow-blue-200 transition hover:-translate-y-0.5 hover:shadow-xl"
          >
            <Home size={18} />
            Go to Home
          </Link>

          <Link
            to="/login"
            className="flex flex-1 items-center justify-center gap-2 rounded-xl border border-slate-200 bg-slate-50 px-5 py-3.5 font-semibold text-slate-700 transition hover:border-blue-200 hover:bg-blue-50 hover:text-blue-600"
          >
            <RefreshCw size={17} />
            Try Again
          </Link>

        </div>

        {/* Back */}
        <button
          type="button"
          onClick={() => {
            if (resetErrorBoundary) {
              resetErrorBoundary();
            } else {
              window.history.back();
            }
          }}
          className="mt-7 inline-flex items-center gap-2 text-sm font-medium text-slate-400 transition hover:text-blue-600"
        >
          <ArrowLeft size={16} />
          Go back
        </button>

      </div>
    </main>
  );
}
