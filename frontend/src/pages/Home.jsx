import { useEffect, useState } from "react";
import {
  Link2,
  Copy,
  Check,
  ArrowRight,
  CheckCircle2,
  Sparkles,
  ExternalLink,
  Clock,
  AlertCircle,
  Info,
} from "lucide-react";
import api from "../services/api";
import toast from "react-hot-toast";
import { Link } from "react-router-dom";
import { useAuth } from "../context/useAuth";

// Keep a stable, browser-scoped identity for guest URL ownership.
function getGuestId() {
  let guestId = localStorage.getItem("tinylink_guest_id");

  if (!guestId) {
    guestId = crypto.randomUUID();
    localStorage.setItem("tinylink_guest_id", guestId);
  }

  return guestId;
}

function Home() {
  const { isAuthenticated } = useAuth();

  const [originalUrl, setOriginalUrl] = useState("");
  const [customAlias, setCustomAlias] = useState("");
  const [expiresAt, setExpiresAt] = useState("");
  const [shortUrl, setShortUrl] = useState("");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [validationError, setValidationError] = useState("");
  const [copied, setCopied] = useState(false);
  const [reused, setReused] = useState(false);

  // Temporary feedback is automatically cleared after 3 seconds.
  useEffect(() => {
    if (!error) return;
    const timer = setTimeout(() => setError(""), 3000);
    return () => clearTimeout(timer);
  }, [error]);

  useEffect(() => {
    if (!validationError) return;
    const timer = setTimeout(() => setValidationError(""), 3000);
    return () => clearTimeout(timer);
  }, [validationError]);

  useEffect(() => {
    if (!copied) return;
    const timer = setTimeout(() => setCopied(false), 3000);
    return () => clearTimeout(timer);
  }, [copied]);

  const handleShorten = async (e) => {
    e.preventDefault();

    const trimmedUrl = originalUrl.trim();
    let parsedUrl;

    try {
      parsedUrl = new URL(trimmedUrl);
    } catch {
      setValidationError(
        trimmedUrl
          ? "Please enter a valid URL, including https://"
          : "Please enter the long URL you want to shorten.",
      );
      return;
    }

    if (!["http:", "https:"].includes(parsedUrl.protocol)) {
      setValidationError("Only HTTP and HTTPS URLs can be shortened.");
      return;
    }

    setValidationError("");
    setLoading(true);
    setError("");
    setShortUrl("");
    setCopied(false);
    setReused(false);

    try {
      const guestId = isAuthenticated ? null : getGuestId();

      const response = await api.post(
        "/shorten",
        {
          originalUrl: trimmedUrl,
          customAlias: customAlias || null,
          expiresAt: expiresAt
            ? new Date(expiresAt).toISOString().slice(0, 19)
            : null,
        },
        {
          headers: guestId ? { "X-Guest-Id": guestId } : {},
        },
      );

      const data = response.data;
      setReused(Boolean(data.reused));
      if (data.reused) {
        toast(
          "This URL already exists! Your existing short link is being reused.",
          {
            icon: "⚠️",
            duration: 4000,
            style: {
              background: "#fff7ed",
              color: "#9a3412",
              border: "1px solid #fed7aa",
            },
          },
        );
      } else {
        toast.success("Short URL created successfully!", {
          duration: 3000,
        });
      }

      const generatedUrl =
        data.shortUrl || data.shortenedUrl || data.shortLink || data.shortCode;

      if (!generatedUrl) {
        throw new Error("Short URL field was not found in the API response.");
      }

      setShortUrl(
        generatedUrl.startsWith("http")
          ? generatedUrl
          : `${window.location.origin}/${generatedUrl}`,
      );
    } catch (err) {
      setError(
        err.response?.data?.message ||
          err.response?.data?.error ||
          err.message ||
          "Unable to shorten URL",
      );
    } finally {
      setLoading(false);
    }
  };

  const handleCopy = async () => {
    setError("");

    try {
      await navigator.clipboard.writeText(shortUrl);
      setCopied(true);
    } catch {
      setError("Unable to copy the URL. Please try again.");
    }
  };

  const inputClass =
    "w-full rounded-xl border border-slate-200 bg-slate-50 px-4 py-3 text-sm text-slate-800 outline-none transition placeholder:text-slate-400 hover:border-slate-300 focus:border-blue-500 focus:bg-white focus:ring-4 focus:ring-blue-100";

  return (
    <main className="flex min-h-full items-center justify-center bg-gradient-to-br from-slate-50 via-white to-blue-50/50 px-5 py-10">
      <section className="mx-auto w-full max-w-5xl text-center">
        {/* Badge */}
        <div className="mb-5 inline-flex items-center gap-2 rounded-full border border-blue-100 bg-white px-4 py-2 text-sm font-medium text-blue-700 shadow-sm">
          <Sparkles size={16} className="text-blue-500" />
          Simple URL Management
        </div>

        {/* Heading */}
        <h1 className="text-4xl font-extrabold leading-tight tracking-tight text-slate-900 md:text-5xl">
          Shorten Your Links.
          <span className="mt-1 block bg-gradient-to-r from-blue-600 to-indigo-600 bg-clip-text text-transparent">
            Simplify Your World.
          </span>
        </h1>

        {/* Description */}
        <p className="mx-auto mt-4 max-w-2xl text-base leading-7 text-slate-500">
          Create short, memorable links and track their performance with
          TinyLink.
        </p>

        {/* Form */}
        <form
          onSubmit={handleShorten}
          noValidate
          className="mt-8 rounded-3xl border border-slate-200 bg-white p-5 text-left shadow-xl shadow-slate-200/60 sm:p-7"
        >
          <div className="mb-5">
            <label className="mb-2 block text-sm font-semibold text-slate-700">
              Enter your long URL
            </label>

            <div className="relative">
              <Link2
                size={19}
                className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-400"
              />

              <input
                type="url"
                value={originalUrl}
                onChange={(e) => {
                  setOriginalUrl(e.target.value);
                  setValidationError("");
                }}
                placeholder="https://example.com/your-long-url"
                aria-invalid={Boolean(validationError)}
                className={`${inputClass} pl-12 ${validationError ? "border-rose-300 bg-rose-50/40 focus:border-rose-400 focus:ring-rose-100" : ""}`}
              />
            </div>

            {validationError && (
              <div
                role="alert"
                className="mt-3 flex items-start gap-2 rounded-xl border border-rose-200 bg-gradient-to-r from-rose-50 to-red-50 px-4 py-3 shadow-sm"
              >
                <AlertCircle
                  size={18}
                  className="mt-0.5 shrink-0 text-rose-600"
                />
                <div>
                  <p className="text-sm font-semibold text-rose-700">
                    Check your URL
                  </p>
                  <p className="mt-0.5 text-xs leading-5 text-rose-600">
                    {validationError}
                  </p>
                </div>
              </div>
            )}
          </div>

          <div className="grid gap-5 md:grid-cols-2">
            <div>
              <label className="mb-2 block text-sm font-semibold text-slate-700">
                Custom alias
                <span className="ml-1 font-normal text-slate-400">
                  (Optional)
                </span>
              </label>

              <input
                type="text"
                value={customAlias}
                onChange={(e) => setCustomAlias(e.target.value)}
                placeholder="my-custom-link"
                className={inputClass}
              />
            </div>

            <div>
              <label className="mb-2 flex items-center gap-2 text-sm font-semibold text-slate-700">
                <Clock size={15} className="text-slate-400" />
                Expiration date
                <span className="font-normal text-slate-400">(Optional)</span>
              </label>

              <input
                type="datetime-local"
                value={expiresAt}
                onChange={(e) => setExpiresAt(e.target.value)}
                className={inputClass}
              />
              <p className="mt-2 flex items-start gap-1.5 text-xs leading-5 text-slate-400">
                <Info size={14} className="mt-0.5 shrink-0 text-blue-500" />
                Leave blank if you don't want this link to expire.
              </p>
            </div>
          </div>

          {/* Shorten Button */}
          <button
            type="submit"
            disabled={loading}
            className="mt-6 flex w-full items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-blue-600 to-indigo-600 py-3.5 font-semibold text-white shadow-lg shadow-blue-200 transition-all duration-200 hover:-translate-y-0.5 hover:from-blue-700 hover:to-indigo-700 hover:shadow-xl disabled:cursor-not-allowed disabled:opacity-60 disabled:hover:translate-y-0"
          >
            {loading ? "Creating your short URL..." : "Shorten URL"}
            {!loading && <ArrowRight size={19} />}
          </button>

          {/* Error Message */}
          {error && (
            <div
              role="alert"
              className="mt-5 overflow-hidden rounded-2xl border border-rose-200 bg-white shadow-md shadow-rose-100/50"
            >
              <div className="flex items-center gap-3 border-b border-rose-100 bg-gradient-to-r from-rose-50 to-red-50 px-5 py-4">
                <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-rose-100 text-rose-600">
                  <AlertCircle size={22} />
                </div>

                <div>
                  <p className="font-bold text-rose-800">
                    Something went wrong!
                  </p>
                  <p className="mt-0.5 text-xs text-rose-600">
                    We couldn't complete your request.
                  </p>
                </div>

                <span className="ml-auto rounded-full bg-rose-100 px-3 py-1 text-xs font-semibold text-rose-700">
                  Error
                </span>
              </div>

              <div className="px-5 py-4">
                <p className="text-sm leading-6 text-slate-600">{error}</p>
              </div>
            </div>
          )}

          {/* Success Result Card */}
          {shortUrl && (
            <div
              className={`mt-6 overflow-hidden rounded-2xl border bg-white shadow-lg ${
                reused
                  ? "border-blue-200 shadow-blue-100/50"
                  : "border-emerald-200 shadow-emerald-100/50"
              }`}
            >
              {/* Success / Existing URL Header */}
              <div
                className={`flex items-center gap-3 border-b px-5 py-4 ${
                  reused
                    ? "border-blue-100 bg-gradient-to-r from-blue-50 to-indigo-50"
                    : "border-emerald-100 bg-gradient-to-r from-emerald-50 to-teal-50"
                }`}
              >
                <div
                  className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-full ${
                    reused
                      ? "bg-blue-100 text-blue-600"
                      : "bg-emerald-100 text-emerald-600"
                  }`}
                >
                  {reused ? <Info size={23} /> : <CheckCircle2 size={23} />}
                </div>

                <div>
                  <p
                    className={`font-bold ${reused ? "text-blue-800" : "text-emerald-800"}`}
                  >
                    {reused
                      ? "Your existing short URL is ready!"
                      : "Your short URL is ready!"}
                  </p>
                  <p
                    className={`mt-0.5 text-xs ${reused ? "text-blue-600" : "text-emerald-600"}`}
                  >
                    {reused
                      ? "You've already shortened this URL. We've reused your existing link."
                      : "Your link has been successfully created."}
                  </p>
                </div>

                <div className="ml-auto">
                  <span
                    className={`rounded-full px-3 py-1 text-xs font-semibold ${
                      reused
                        ? "bg-blue-100 text-blue-700"
                        : "bg-emerald-100 text-emerald-700"
                    }`}
                  >
                    {reused ? "Existing" : "Success"}
                  </span>
                </div>
              </div>

              {/* URL Content */}
              <div className="p-4 sm:p-5">
                <label className="mb-2 block text-xs font-semibold uppercase tracking-wider text-slate-400">
                  Your shortened link
                </label>

                <div className="flex flex-col gap-3 sm:flex-row">
                  <div className="flex min-w-0 flex-1 items-center gap-3 rounded-xl border border-slate-200 bg-slate-50 px-4 py-3 transition hover:border-blue-200">
                    <Link2 size={19} className="shrink-0 text-blue-600" />

                    <input
                      readOnly
                      value={shortUrl}
                      className="w-full min-w-0 bg-transparent text-sm font-semibold text-slate-800 outline-none sm:text-base"
                    />

                    <a
                      href={shortUrl}
                      target="_blank"
                      rel="noopener noreferrer"
                      title="Open short URL"
                      className="shrink-0 text-slate-400 transition hover:text-blue-600"
                    >
                      <ExternalLink size={18} />
                    </a>
                  </div>

                  <button
                    type="button"
                    onClick={handleCopy}
                    className={`flex items-center justify-center gap-2 rounded-xl px-6 py-3 font-semibold text-white shadow-md transition-all duration-200 hover:-translate-y-0.5 ${
                      copied
                        ? "bg-emerald-600 shadow-emerald-200"
                        : "bg-gradient-to-r from-blue-600 to-indigo-600 shadow-blue-200 hover:shadow-lg"
                    }`}
                  >
                    {copied ? (
                      <>
                        <Check size={19} />
                        Copied!
                      </>
                    ) : (
                      <>
                        <Copy size={19} />
                        Copy URL
                      </>
                    )}
                  </button>
                </div>

                {/* Copy Success Message */}
                {copied && (
                  <div className="mt-3 flex items-center gap-2 rounded-xl border border-emerald-100 bg-gradient-to-r from-emerald-50 to-teal-50 px-4 py-3">
                    <CheckCircle2
                      size={17}
                      className="shrink-0 text-emerald-600"
                    />

                    <p className="text-xs font-semibold text-emerald-700">
                      Link copied successfully to clipboard!
                    </p>
                  </div>
                )}
              </div>
            </div>
          )}
        </form>

        {/* Guest users only */}
        {!isAuthenticated && (
          <div className="mt-6">
            <Link
              to="/register"
              className="inline-flex items-center gap-2 text-sm font-semibold text-blue-600 transition hover:text-indigo-700 hover:underline"
            >
              Create an account to manage your URLs
              <ArrowRight size={16} />
            </Link>
          </div>
        )}
      </section>
    </main>
  );
}

export default Home;
