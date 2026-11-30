
import { useEffect, useState } from "react";
import { useParams, Link } from "react-router-dom";
import {
  BarChart3,
  ArrowLeft,
  Link2,
  MousePointerClick,
  CalendarDays,
  Check,
  ExternalLink,
  Clock3,
  Activity,
  Loader2,
  AlertCircle,
} from "lucide-react";

import {
  ResponsiveContainer,
  BarChart,
  Bar,
  XAxis,
  YAxis,
  Tooltip,
  CartesianGrid,
} from "recharts";

import api from "../services/api";
import { BACKEND_BASE_URL } from "../config";

// Convert 24-hour time into 12-hour display format.
// Example: 18:00 -> 6 PM
function formatHour(hour) {
  const value = Number(hour);

  if (Number.isNaN(value) || value < 0 || value > 23) {
    return String(hour);
  }

  if (value === 0) return "12 AM";
  if (value < 12) return `${value} AM`;
  if (value === 12) return "12 PM";

  return `${value - 12} PM`;
}

// Extract hour from values such as "18:00" or "2026-11-26T18:13:43".
function extractHour(value) {
  const match = String(value).match(/(?:T|\b)(\d{1,2}):\d{2}/);

  if (match) {
    const hour = Number(match[1]);
    return hour >= 0 && hour <= 23 ? hour : null;
  }

  const numericHour = Number(value);

  if (Number.isInteger(numericHour) && numericHour >= 0 && numericHour <= 23) {
    return numericHour;
  }

  return null;
}

// Create a complete 24-hour chart without changing backend hour values.
function normalizeChartData(analytics) {
  const rawData =
    analytics?.clicksByHour ??
    analytics?.clicksPerHour ??
    [];

  const hourlyCounts = {};

  // Handle backend object/map
  if (rawData && !Array.isArray(rawData) && typeof rawData === "object") {
    Object.entries(rawData).forEach(([hourLabel, count]) => {
      const hour = extractHour(hourLabel);

      if (hour !== null) {
        hourlyCounts[hour] =
          (hourlyCounts[hour] || 0) + Number(count || 0);
      }
    });
  }

  // Handle backend array
  if (Array.isArray(rawData)) {
    rawData.forEach((item) => {
      const hour = extractHour(
        item.hour ?? item.label ?? item.timestamp
      );

      if (hour !== null) {
        const count = Number(
          item.clicks ?? item.count ?? item.total ?? 0
        );

        hourlyCounts[hour] =
          (hourlyCounts[hour] || 0) + count;
      }
    });
  }

  // Always return all 24 hours
  return Array.from({ length: 24 }, (_, hour) => ({
    hour: formatHour(hour),
    clicks: hourlyCounts[hour] || 0,
    hourNumber: hour,
  }));
}

// Format backend LocalDateTime strings without timezone shifting.
// Example: 2026-11-26T18:06:29 -> 26 Nov 2026, 6:06 PM
function formatLocalDateTime(value) {
  if (!value) return "Not available";

  const match = String(value).match(
    /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})(?::(\d{2}))?/
  );

  if (!match) return String(value);

  const [, year, month, day, hour, minute] = match;

  const monthName = new Date(
    Number(year),
    Number(month) - 1,
    1
  ).toLocaleString("en-IN", { month: "short" });

  const hourNumber = Number(hour);
  const formattedHour =
    hourNumber === 0
      ? 12
      : hourNumber > 12
        ? hourNumber - 12
        : hourNumber;

  const period = hourNumber >= 12 ? "PM" : "AM";

  return `${Number(day)} ${monthName} ${year}, ${formattedHour}:${minute} ${period}`;
}

// Custom chart tooltip
function CustomTooltip({ active, payload, label }) {
  if (!active || !payload || !payload.length) {
    return null;
  }

  return (
    <div className="rounded-xl border border-slate-200 bg-white px-4 py-3 shadow-xl">
      <p className="text-xs font-medium text-slate-500">
        {label}
      </p>

      <p className="mt-1 text-lg font-bold text-blue-600">
        {payload[0].value} clicks
      </p>
    </div>
  );
}

function Analytics() {
  const { shortCode } = useParams();

  const [stats, setStats] = useState(null);
  const [analytics, setAnalytics] = useState(null);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [copied, setCopied] = useState(false);

  useEffect(() => {
    let isMounted = true;

    const fetchAnalytics = async () => {
      setLoading(true);
      setError("");

      try {
        const [statsResponse, analyticsResponse] = await Promise.all([
          api.get(`/stats/${shortCode}`),
          api.get(`/analytics/${shortCode}`),
        ]);

        if (isMounted) {
          setStats(statsResponse.data);
          setAnalytics(analyticsResponse.data);
        }
      } catch (err) {
        if (isMounted) {
          setStats(null);
          setAnalytics(null);

          setError(
            err.response?.data?.message ||
            err.response?.data?.error ||
            "Unable to load analytics"
          );
        }
      } finally {
        if (isMounted) {
          setLoading(false);
        }
      }
    };

    fetchAnalytics();

    return () => {
      isMounted = false;
    };
  }, [shortCode]);

  const copyShortUrl = async () => {
    try {
      await navigator.clipboard.writeText(
        `${BACKEND_BASE_URL}/api/${shortCode}`
      );

      setCopied(true);

      setTimeout(() => setCopied(false), 2000);
    } catch {
      setError("Unable to copy short URL");
    }
  };

  if (loading) {
    return (
      <div className="min-h-screen bg-slate-50 flex items-center justify-center">
        <div className="flex flex-col items-center gap-3">
          <Loader2 size={34} className="animate-spin text-blue-600" />
          <p className="text-sm font-medium text-slate-500">
            Loading URL analytics...
          </p>
        </div>
      </div>
    );
  }

  if (error || !analytics || !stats) {
    return (
      <div className="min-h-screen bg-slate-50 px-5 py-16">
        <div className="max-w-xl mx-auto rounded-2xl border border-red-100 bg-white p-8 text-center shadow-sm">
          <div className="mx-auto mb-4 flex h-14 w-14 items-center justify-center rounded-full bg-red-50">
            <AlertCircle size={28} className="text-red-500" />
          </div>

          <h2 className="text-xl font-bold text-slate-900">
            Unable to load analytics
          </h2>

          <p className="mt-2 text-sm text-slate-500">
            {error || "Analytics information is not available."}
          </p>

          <Link
            to="/dashboard"
            className="mt-6 inline-flex items-center gap-2 rounded-xl bg-blue-600 px-5 py-3 text-sm font-semibold text-white transition hover:bg-blue-700"
          >
            <ArrowLeft size={17} />
            Back to dashboard
          </Link>
        </div>
      </div>
    );
  }

  const chartData = normalizeChartData(analytics);

  const totalClicks =
    stats?.clickCount ??
    stats?.totalClicks ??
    analytics?.totalClicks ??
    0;

  const createdAt =
    stats?.createdAt ??
    analytics?.createdAt;

  const originalUrl =
    stats?.originalUrl ??
    analytics?.originalUrl;

  const maxClicks = Math.max(
    ...chartData.map((item) => item.clicks),
    0
  );

  return (
    <div className="min-h-screen bg-slate-50 px-5 py-8 md:px-8">
      <div className="max-w-7xl mx-auto">

        {/* Page Header */}
        <div className="mt-7 mb-8 flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex items-center gap-4">
            <div className="flex h-14 w-14 items-center justify-center rounded-2xl bg-gradient-to-br from-blue-500 to-indigo-600 text-white shadow-lg shadow-blue-200">
              <BarChart3 size={29} />
            </div>

            <div>
              <h1 className="text-2xl md:text-3xl font-extrabold tracking-tight text-slate-900">
                URL Analytics
              </h1>

              <p className="mt-1 text-sm text-slate-500">
                Performance overview for your shortened link
              </p>
            </div>
          </div>

        </div>

        {/* URL Information */}
        <div className="mb-7 rounded-2xl border border-blue-100 bg-gradient-to-r from-blue-50 via-white to-indigo-50 p-5 md:p-6">
          <div className="flex flex-col gap-3">
            <div className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-blue-600">
              <Link2 size={16} />
              Shortened link
            </div>

            <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
              <div>
                <p className="text-xl font-extrabold text-slate-900">
                  {shortCode}
                </p>

                <p className="mt-1 break-all text-sm text-slate-500">
                  {originalUrl || "Original URL not available"}
                </p>
              </div>

              <button
                onClick={copyShortUrl}
                className="inline-flex shrink-0 items-center justify-center gap-2 self-start rounded-lg bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-blue-700 sm:self-center"
              >
                {copied ? <Check size={16} /> : <ExternalLink size={16} />}
                {copied ? "Copied" : "Copy link"}
              </button>
            </div>
          </div>
        </div>

        {/* Summary Cards */}
        <div className="mb-8 grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-3">

          {/* Total Clicks */}
          <div className="group rounded-2xl border border-slate-200 bg-white p-6 shadow-sm transition-all duration-300 hover:-translate-y-1 hover:shadow-lg">
            <div className="flex items-center justify-between">
              <div>
                <p className="text-sm font-medium text-slate-500">
                  Total Clicks
                </p>

                <h2 className="mt-3 text-3xl font-extrabold text-slate-900">
                  {totalClicks}
                </h2>

                <p className="mt-1 text-xs text-slate-400">
                  Total link visits
                </p>
              </div>

              <div className="rounded-2xl bg-blue-50 p-4 transition group-hover:bg-blue-100">
                <MousePointerClick size={26} className="text-blue-600" />
              </div>
            </div>
          </div>

          {/* Short Code */}
          <div className="group rounded-2xl border border-slate-200 bg-white p-6 shadow-sm transition-all duration-300 hover:-translate-y-1 hover:shadow-lg">
            <div className="flex items-center justify-between">
              <div>
                <p className="text-sm font-medium text-slate-500">
                  Short Code
                </p>

                <h2 className="mt-3 text-2xl font-extrabold text-slate-900">
                  {shortCode}
                </h2>

                <p className="mt-1 text-xs text-slate-400">
                  Your unique link identifier
                </p>
              </div>

              <div className="rounded-2xl bg-indigo-50 p-4">
                <Link2 size={26} className="text-indigo-600" />
              </div>
            </div>
          </div>

          {/* Created Date */}
          <div className="group rounded-2xl border border-slate-200 bg-white p-6 shadow-sm transition-all duration-300 hover:-translate-y-1 hover:shadow-lg">
            <div className="flex items-center justify-between">
              <div>
                <p className="text-sm font-medium text-slate-500">
                  Created Date
                </p>

                <h2 className="mt-3 text-lg font-extrabold text-slate-900">
                  {createdAt
                    ? formatLocalDateTime(createdAt).split(",")[0]
                    : "Not available"}
                </h2>

                <p className="mt-1 text-xs text-slate-400">
                  {createdAt
                    ? formatLocalDateTime(createdAt).split(",")[1]
                    : "Creation date"}
                </p>
              </div>

              <div className="rounded-2xl bg-purple-50 p-4">
                <CalendarDays size={26} className="text-purple-600" />
              </div>
            </div>
          </div>
        </div>

        {/* Hourly Click Activity */}
        <div className="mb-8 overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">

          <div className="flex flex-col gap-3 border-b border-slate-100 p-5 md:flex-row md:items-center md:justify-between md:p-6">
            <div>
              <div className="flex items-center gap-2">
                <div className="rounded-lg bg-blue-50 p-2">
                  <Activity size={19} className="text-blue-600" />
                </div>

                <h2 className="text-lg font-bold text-slate-900">
                  Click Activity by Hour
                </h2>
              </div>

              <p className="mt-2 text-sm text-slate-500">
                See when your shortened link receives clicks.
              </p>
            </div>

            <div className="inline-flex items-center gap-2 self-start rounded-full border border-blue-100 bg-blue-50 px-3 py-1.5 text-xs font-bold text-blue-700">
              <Clock3 size={14} />
              24-hour overview
            </div>
          </div>

          <div className="p-4 pt-6 md:p-6">
            {totalClicks === 0 ? (
              <div className="flex h-[300px] flex-col items-center justify-center text-center">
                <div className="rounded-full bg-slate-100 p-4">
                  <BarChart3 size={30} className="text-slate-400" />
                </div>

                <p className="mt-4 font-semibold text-slate-700">
                  No clicks recorded yet
                </p>

                <p className="mt-1 text-sm text-slate-400">
                  Your hourly activity will appear here.
                </p>
              </div>
            ) : (
              <ResponsiveContainer width="100%" height={340}>
                <BarChart
                  data={chartData}
                  margin={{
                    top: 12,
                    right: 12,
                    left: -15,
                    bottom: 5,
                  }}
                  barCategoryGap="25%"
                >
                  <CartesianGrid
                    strokeDasharray="4 4"
                    vertical={false}
                    stroke="#E2E8F0"
                  />

                  <XAxis
                    dataKey="hour"
                    interval={2}
                    tick={{ fill: "#64748B", fontSize: 11 }}
                    axisLine={false}
                    tickLine={false}
                    tickMargin={12}
                  />

                  <YAxis
                    allowDecimals={false}
                    domain={[0, Math.max(maxClicks, 1)]}
                    tick={{ fill: "#64748B", fontSize: 12 }}
                    axisLine={false}
                    tickLine={false}
                    tickMargin={10}
                  />

                  <Tooltip
                    content={<CustomTooltip />}
                    cursor={{ fill: "#EFF6FF" }}
                  />

                  <Bar
                    dataKey="clicks"
                    name="Clicks"
                    fill="#2563EB"
                    radius={[6, 6, 0, 0]}
                    maxBarSize={24}
                  />
                </BarChart>
              </ResponsiveContainer>
            )}
          </div>

          <div className="border-t border-slate-100 bg-slate-50/70 px-5 py-3">
            <p className="text-xs text-slate-500">
              Hour labels use the hour values supplied by your backend.
              No additional timezone conversion is applied.
            </p>
          </div>
        </div>


        {/* Bottom Navigation */}
        <div className="mt-7 flex justify-center">
          <Link
            to="/dashboard"
            className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-5 py-3 text-sm font-semibold text-slate-600 shadow-sm transition hover:border-blue-200 hover:bg-blue-50 hover:text-blue-700"
          >
            <ArrowLeft size={17} />
            Back to dashboard
          </Link>
        </div>

      </div>
    </div>
  );
}

export default Analytics;
