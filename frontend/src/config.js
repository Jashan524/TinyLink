// Centralized backend URLs.
// Local development uses localhost; Vercel uses the VITE_* environment variables.
export const BACKEND_BASE_URL = (
  import.meta.env.VITE_BACKEND_BASE_URL || "http://localhost:8080"
).replace(/\\/$/, "");

export const API_BASE_URL = (
  import.meta.env.VITE_API_BASE_URL || `${BACKEND_BASE_URL}/api`
).replace(/\\/$/, "");
