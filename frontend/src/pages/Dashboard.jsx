
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import {
  Copy,
  Trash2,
  BarChart3,
  Plus,
  Link2,
  MousePointerClick,
  Check,
  X,
  AlertTriangle,
  Loader2,
  Search,
} from "lucide-react";
import { Link } from "react-router-dom";
import api from "../services/api";
import { BACKEND_BASE_URL } from "../config";

function Dashboard() {
  const [urls, setUrls] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);

  const [searchTerm, setSearchTerm] = useState("");
  const [debouncedSearch, setDebouncedSearch] = useState("");
  const latestRequestRef = useRef(0);
  const searchTermRef = useRef("");

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [copiedCode, setCopiedCode] = useState("");

  // Delete modal states
  const [urlToDelete, setUrlToDelete] = useState(null);
  const [deleting, setDeleting] = useState(false);

  // Dashboard summary
  const totalClicks = useMemo(
    () => urls.reduce((total, url) => total + (url.clickCount || 0), 0),
    [urls]
  );

  // Debounce search input to avoid sending a request on every keystroke.
  useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedSearch(searchTerm.trim());
      setPage(0);
    }, 350);

    return () => clearTimeout(timer);
  }, [searchTerm]);

  // Fetch URLs. Ignore stale responses so an older search cannot overwrite a newer one.
  const fetchUrls = useCallback(async () => {
    const currentSearch = debouncedSearch;

    // While the debounce timer is pending, do not fetch results for the previous term.
    if (searchTermRef.current.trim() !== currentSearch) return;

    const requestId = ++latestRequestRef.current;

    try {
      const response = await api.get("/urls", {
        params: {
          page,
          size: 10,
          search: currentSearch || undefined,
        },
      });

      if (
        requestId !== latestRequestRef.current ||
        searchTermRef.current.trim() !== currentSearch
      ) {
        return;
      }

      const data = response.data;
      setUrls(data.content || data.urls || []);
      setTotalPages(data.totalPages || 0);
      setError("");
    } catch (err) {
      if (requestId !== latestRequestRef.current) return;

      setUrls([]);
      setTotalPages(0);
      setError(
        err.response?.data?.message ||
        err.response?.data?.error ||
        "Unable to fetch URLs"
      );
    } finally {
      if (requestId === latestRequestRef.current) {
        setLoading(false);
      }
    }
  }, [page, debouncedSearch]);

  // Fetch URLs and refresh click counts.
  useEffect(() => {
    fetchUrls();
    const interval = setInterval(fetchUrls, 3000);
    return () => clearInterval(interval);
  }, [fetchUrls]);

  // Open delete confirmation modal
  const openDeleteModal = (url) => {
    setUrlToDelete(url);
    setError("");
  };

  // Close delete confirmation modal
  const closeDeleteModal = () => {
    if (deleting) return;
    setUrlToDelete(null);
  };

  // Confirm and delete URL
  const confirmDelete = async () => {
    if (!urlToDelete || deleting) return;

    setDeleting(true);
    setError("");

    try {
      await api.delete(`/${urlToDelete.shortCode}`);

      const deletedCode = urlToDelete.shortCode;

      // Immediately remove deleted URL from frontend
      const updatedUrls = urls.filter(
        (url) => url.shortCode !== deletedCode
      );

      setUrls(updatedUrls);
      setUrlToDelete(null);

      // If current page becomes empty, go to previous page
      if (updatedUrls.length === 0 && page > 0) {
        setPage((previousPage) => previousPage - 1);
        setLoading(true);
      } else {
        await fetchUrls();
      }

    } catch (err) {
      setError(
        err.response?.data?.message ||
        err.response?.data?.error ||
        "Unable to delete URL"
      );
    } finally {
      setDeleting(false);
    }
  };

  // Copy URL
  const copyUrl = async (shortCode) => {
    const shortUrl = `${BACKEND_BASE_URL}/api/${shortCode}`;

    try {
      await navigator.clipboard.writeText(shortUrl);

      setCopiedCode(shortCode);

      setTimeout(() => {
        setCopiedCode((current) =>
          current === shortCode ? "" : current
        );
      }, 2000);

    } catch {
      setError("Unable to copy URL");
    }
  };

  return (
    <div className="min-h-full bg-slate-50 px-5 py-8 md:px-8">
      <div className="max-w-7xl mx-auto">

        {/* Header */}
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-5 mb-8">
          <div>
            <div className="flex items-center gap-3">
              <div className="bg-blue-100 p-2.5 rounded-xl">
                <Link2 className="text-blue-600" size={24} />
              </div>

              <h1 className="text-3xl font-bold text-slate-900">
                My URLs
              </h1>
            </div>

            <p className="text-slate-500 mt-2">
              Manage, organize and track your shortened links.
            </p>
          </div>

          <Link
            to="/"
            className="inline-flex items-center justify-center gap-2 bg-blue-600 hover:bg-blue-700 text-white font-semibold px-5 py-3 rounded-xl shadow-sm hover:shadow-md transition-all"
          >
            <Plus size={19} />
            Create New URL
          </Link>
        </div>

        {/* Summary Cards */}
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-5 mb-7">

          {/* Total URLs */}
          <div className="bg-white border border-slate-200 rounded-2xl p-5 shadow-sm">
            <div className="flex items-center justify-between">
              <div>
                <p className="text-sm text-slate-500 font-medium">
                  Total Short URLs
                </p>

                <h2 className="text-3xl font-bold text-slate-900 mt-2">
                  {urls.length}
                </h2>
              </div>

              <div className="bg-blue-50 p-3 rounded-xl">
                <Link2 className="text-blue-600" size={25} />
              </div>
            </div>
          </div>

          {/* Total Clicks */}
          <div className="bg-white border border-slate-200 rounded-2xl p-5 shadow-sm">
            <div className="flex items-center justify-between">
              <div>
                <p className="text-sm text-slate-500 font-medium">
                  Total Clicks
                </p>

                <h2 className="text-3xl font-bold text-slate-900 mt-2">
                  {totalClicks}
                </h2>
              </div>

              <div className="bg-green-50 p-3 rounded-xl">
                <MousePointerClick className="text-green-600" size={25} />
              </div>
            </div>
          </div>
        </div>

        {/* URL Management Section */}
        <div className="bg-white border border-slate-200 rounded-2xl shadow-sm overflow-hidden">

          {/* Table Header */}
          <div className="p-5 md:p-6 border-b border-slate-200">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
              <div>
                <h2 className="text-lg font-bold text-slate-900">
                  Your shortened links
                </h2>

                <p className="text-sm text-slate-500 mt-1">
                  View and manage all your URLs.
                </p>
              </div>

              <div className="flex flex-col sm:flex-row sm:items-center gap-3">
                {/* Search by original URL */}
                <div className="relative w-full sm:w-72">
                  <Search
                    size={18}
                    className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400"
                  />

                  <input
                    type="search"
                    value={searchTerm}
                    onChange={(e) => {
                      const value = e.target.value;
                      searchTermRef.current = value;
                      // Invalidate any request started for the previous search term.
                      latestRequestRef.current += 1;
                      setSearchTerm(value);
                      setUrls([]);
                      setLoading(true);
                    }}
                    placeholder="Search original URL..."
                    aria-label="Search original URL"
                    className="w-full rounded-lg border border-slate-200 bg-slate-50 py-2.5 pl-10 pr-4 text-sm text-slate-700 outline-none transition placeholder:text-slate-400 hover:border-slate-300 focus:border-blue-500 focus:bg-white focus:ring-4 focus:ring-blue-100"
                  />
                </div>

              </div>
            </div>
          </div>

          {/* URL Table */}
          <div className="overflow-x-auto">
            <table className="w-full text-left">

              <thead>
                <tr className="bg-slate-50 text-slate-500 text-xs uppercase tracking-wider">
                  <th className="px-6 py-4 font-semibold">
                    Short Code
                  </th>

                  <th className="px-6 py-4 font-semibold">
                    Original URL
                  </th>

                  <th className="px-6 py-4 font-semibold">
                    Clicks
                  </th>

                  <th className="px-6 py-4 font-semibold">
                    Actions
                  </th>
                </tr>
              </thead>

              <tbody>

                {/* Loading */}
                {loading ? (
                  <tr>
                    <td colSpan="4" className="py-12 text-center">
                      <div className="flex flex-col items-center gap-3">
                        <Loader2
                          size={28}
                          className="animate-spin text-blue-600"
                        />

                        <p className="text-slate-500">
                          Loading your URLs...
                        </p>
                      </div>
                    </td>
                  </tr>

                ) : error ? (

                  /* API Error */
                  <tr>
                    <td colSpan="4" className="py-12 text-center">
                      <div className="flex flex-col items-center gap-3">
                        <div className="bg-red-50 p-4 rounded-full">
                          <AlertTriangle
                            size={30}
                            className="text-red-500"
                          />
                        </div>

                        <p className="font-semibold text-red-600">
                          Unable to fetch URLs
                        </p>

                        <p className="text-sm text-slate-500">
                          {error}
                        </p>

                        <button
                          onClick={() => {
                            setLoading(true);
                            fetchUrls();
                          }}
                          className="mt-2 rounded-lg bg-blue-600 px-5 py-2 text-sm font-semibold text-white transition hover:bg-blue-700"
                        >
                          Try Again
                        </button>
                      </div>
                    </td>
                  </tr>

                ) : urls.length === 0 ? (

                  /* Empty State */
                  <tr>
                    <td colSpan="4" className="py-12 text-center">
                      <div className="flex flex-col items-center">
                        <div className="bg-slate-100 p-4 rounded-full mb-3">
                          <Link2 size={28} className="text-slate-400" />
                        </div>

                        <p className="font-semibold text-slate-700">
                          {debouncedSearch ? "No matching URLs found" : "No URLs found"}
                        </p>

                        <p className="text-sm text-slate-500 mt-1">
                          {debouncedSearch
                            ? "Try a different original URL or clear your search."
                            : "Create your first short URL to get started."}
                        </p>

                        {debouncedSearch ? (
                          <button
                            type="button"
                            onClick={() => setSearchTerm("")}
                            className="text-blue-600 font-semibold text-sm mt-4 hover:underline"
                          >
                            Clear search
                          </button>
                        ) : (
                          <Link
                            to="/"
                            className="text-blue-600 font-semibold text-sm mt-4 hover:underline"
                          >
                            Create a URL →
                          </Link>
                        )}
                      </div>
                    </td>
                  </tr>

                ) : (

                  /* URL List */
                  urls.map((url) => (
                    <tr
                      key={url.id || url.shortCode}
                      className="border-t border-slate-100 hover:bg-blue-50/40 transition-colors"
                    >
                      {/* Short Code */}
                      <td className="px-6 py-4">
                        <a
                          href={`${BACKEND_BASE_URL}/api/${url.shortCode}`}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="inline-flex items-center bg-blue-50 text-blue-700 font-semibold px-3 py-1.5 rounded-lg hover:bg-blue-100 transition"
                        >
                          {url.shortCode}
                        </a>
                      </td>

                      {/* Original URL */}
                      <td className="px-6 py-4">
                        <p
                          className="max-w-md truncate text-sm text-slate-600"
                          title={url.originalUrl}
                        >
                          {url.originalUrl}
                        </p>
                      </td>

                      {/* Click Count */}
                      <td className="px-6 py-4">
                        <span className="inline-flex items-center gap-2 text-slate-700 font-semibold">
                          <MousePointerClick
                            size={16}
                            className="text-slate-400"
                          />

                          {url.clickCount ?? 0}
                        </span>
                      </td>

                      {/* Actions */}
                      <td className="px-6 py-4">
                        <div className="flex items-center gap-3">

                          {/* Copy */}
                          <button
                            title="Copy short URL"
                            onClick={() => copyUrl(url.shortCode)}
                            className="p-2 rounded-lg text-blue-600 hover:bg-blue-100 transition"
                          >
                            {copiedCode === url.shortCode ? (
                              <Check size={18} />
                            ) : (
                              <Copy size={18} />
                            )}
                          </button>

                          {/* Analytics */}
                          <Link
                            title="View analytics"
                            to={`/analytics/${url.shortCode}`}
                            className="p-2 rounded-lg text-green-600 hover:bg-green-100 transition"
                          >
                            <BarChart3 size={18} />
                          </Link>

                          {/* Delete */}
                          <button
                            title="Delete URL"
                            onClick={() => openDeleteModal(url)}
                            className="p-2 rounded-lg text-red-500 hover:bg-red-100 transition"
                          >
                            <Trash2 size={18} />
                          </button>

                        </div>
                      </td>
                    </tr>
                  ))
                )}

              </tbody>
            </table>
          </div>

          {/* Pagination */}
          <div className="flex flex-col sm:flex-row items-center justify-between gap-4 px-5 md:px-6 py-4 border-t border-slate-200">

            <p className="text-sm text-slate-500">
              Page {page + 1} of {Math.max(totalPages, 1)}
            </p>

            <div className="flex items-center gap-3">
              <button
                disabled={page === 0 || loading}
                onClick={() => {
                  setLoading(true);
                  setPage(page - 1);
                }}
                className="border border-slate-200 px-4 py-2 rounded-lg text-sm font-medium text-slate-600 hover:bg-slate-50 disabled:opacity-40 disabled:cursor-not-allowed transition"
              >
                Previous
              </button>

              <button
                disabled={page + 1 >= totalPages || loading}
                onClick={() => {
                  setLoading(true);
                  setPage(page + 1);
                }}
                className="border border-slate-200 px-4 py-2 rounded-lg text-sm font-medium text-slate-600 hover:bg-slate-50 disabled:opacity-40 disabled:cursor-not-allowed transition"
              >
                Next
              </button>
            </div>
          </div>

        </div>
      </div>

      {/* Delete Confirmation Modal */}
      {urlToDelete && (
        <div
          className="fixed inset-0 z-[100] flex items-center justify-center bg-slate-900/50 backdrop-blur-sm px-4"
          onClick={closeDeleteModal}
        >
          <div
            role="dialog"
            aria-modal="true"
            aria-labelledby="delete-modal-title"
            className="relative w-full max-w-xl rounded-[22px] bg-white p-6 sm:p-8 shadow-2xl animate-in fade-in zoom-in-95 duration-200"
            onClick={(e) => e.stopPropagation()}
          >

            {/* Close Button */}
            <button
              type="button"
              onClick={closeDeleteModal}
              disabled={deleting}
              aria-label="Close modal"
              className="absolute right-5 top-5 rounded-lg p-2 text-slate-400 transition-colors hover:bg-slate-100 hover:text-slate-700 disabled:opacity-50"
            >
              <X size={20} />
            </button>

            {/* Warning Icon */}
            <div className="flex justify-center mb-6">
              <div className="flex h-20 w-20 items-center justify-center rounded-full bg-red-50">
                <AlertTriangle
                  size={36}
                  strokeWidth={2}
                  className="text-red-500"
                />
              </div>
            </div>

            {/* Modal Heading */}
            <div className="text-center">
              <h2
                id="delete-modal-title"
                className="text-2xl font-bold text-slate-900"
              >
                Delete this URL?
              </h2>

              <p className="mt-3 text-base leading-7 text-slate-500">
                Are you sure you want to delete this shortened URL?
                This action will deactivate the link.
              </p>
            </div>

            {/* Attractive Short URL Preview */}
            <div className="mt-6 rounded-2xl border border-blue-100 bg-gradient-to-br from-blue-50 via-white to-indigo-50 p-4">

              {/* Preview Header */}
              <div className="flex items-center justify-between mb-3">
                <div className="flex items-center gap-2">
                  <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-blue-100">
                    <Link2 size={18} className="text-blue-600" />
                  </div>

                  <div>
                    <p className="text-xs font-bold uppercase tracking-wider text-slate-600">
                      Shortened URL
                    </p>

                    <p className="text-[11px] text-slate-400">
                      Your TinyLink address
                    </p>
                  </div>
                </div>

                <span className="rounded-full bg-blue-100 px-3 py-1.5 text-[10px] font-bold tracking-wide text-blue-700">
                  SHORT LINK
                </span>
              </div>

              {/* URL and Copy Button */}
              <div className="flex items-center gap-2 rounded-xl border border-blue-100 bg-white px-3 py-3 shadow-sm">
                <Link2
                  size={18}
                  className="shrink-0 text-blue-500"
                />

                <span className="min-w-0 flex-1 truncate text-sm font-bold text-blue-700">
                  {`${BACKEND_BASE_URL}/api/${urlToDelete.shortCode}`}
                </span>

                <button
                  type="button"
                  onClick={() => copyUrl(urlToDelete.shortCode)}
                  title="Copy short URL"
                  className="shrink-0 rounded-lg bg-blue-50 p-2 text-blue-600 transition-colors hover:bg-blue-100"
                >
                  {copiedCode === urlToDelete.shortCode ? (
                    <Check size={17} />
                  ) : (
                    <Copy size={17} />
                  )}
                </button>
              </div>

              <p className="mt-3 text-xs text-slate-500">
                This link will be deactivated if you delete it.
              </p>
            </div>

            {/* Modal Actions */}
            <div className="mt-7 flex flex-col-reverse sm:flex-row items-center gap-3">
              <button
                type="button"
                onClick={closeDeleteModal}
                disabled={deleting}
                className="w-full flex-1 rounded-xl border border-slate-200 bg-white px-5 py-3.5 text-sm font-bold text-slate-600 transition-all hover:bg-slate-50 hover:border-slate-300 disabled:opacity-50"
              >
                Cancel
              </button>

              <button
                type="button"
                onClick={confirmDelete}
                disabled={deleting}
                className="w-full flex-1 flex items-center justify-center gap-2 rounded-xl bg-red-600 px-5 py-3.5 text-sm font-bold text-white shadow-md shadow-red-200 transition-all hover:bg-red-700 hover:shadow-lg hover:shadow-red-200 disabled:cursor-not-allowed disabled:opacity-70"
              >
                {deleting ? (
                  <>
                    <Loader2 size={18} className="animate-spin" />
                    Deleting...
                  </>
                ) : (
                  <>
                    <Trash2 size={18} />
                    Delete URL
                  </>
                )}
              </button>
            </div>

          </div>
        </div>
      )}

    </div>
  );
}

export default Dashboard;
