import { useEffect, useRef } from "react";
import { useNavigate } from "react-router-dom";
import toast from "react-hot-toast";
import { useAuth } from "../context/useAuth";

function OAuthCallback() {
  const navigate = useNavigate();
  const { login } = useAuth();
  const handled = useRef(false);

  useEffect(() => {
    if (handled.current) return;
    handled.current = true;

    const params = new URLSearchParams(window.location.hash.replace(/^#/, ""));
    const token = params.get("token");

    // Remove the token from the visible browser URL immediately.
    window.history.replaceState(null, document.title, window.location.pathname);

    if (!token) {
      toast.error("Google login could not be completed. Please try again.");
      navigate("/login", { replace: true });
      return;
    }

    login(token);
    toast.success("Google login successful!");
    navigate("/dashboard", { replace: true });
  }, [login, navigate]);

  return (
    <div className="min-h-[60vh] flex items-center justify-center">
      <div className="text-center">
        <div className="mx-auto mb-3 h-9 w-9 animate-spin rounded-full border-4 border-blue-600 border-t-transparent" />
        <p className="text-slate-600">Completing your TinyLink login...</p>
      </div>
    </div>
  );
}

export default OAuthCallback;
