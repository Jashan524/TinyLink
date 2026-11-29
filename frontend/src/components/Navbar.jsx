
import { useState } from "react";
import { Link, NavLink, useNavigate } from "react-router-dom";
import {
  Link2,
  LogOut,
  LayoutDashboard,
  Home,
  ArrowUpRight,
  Menu,
  X,
  Zap,
} from "lucide-react";
import { useAuth } from "../context/useAuth";

function Navbar() {
  const { isAuthenticated, logout } = useAuth();
  const navigate = useNavigate();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  const handleLogout = () => {
    logout();
    setMobileMenuOpen(false);
    navigate("/");
  };

  const closeMenu = () => setMobileMenuOpen(false);

  const navClass = ({ isActive }) =>
    `flex items-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold transition-all duration-200 ${
      isActive
        ? "bg-blue-50 text-blue-700 shadow-sm"
        : "text-slate-600 hover:bg-slate-50 hover:text-blue-600"
    }`;

  // Common Logout button styling for desktop and mobile
  const logoutButtonClass =
    "group flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-5 py-2.5 text-sm font-semibold text-slate-600 shadow-sm transition-all duration-300 hover:!border-red-300 hover:!bg-red-50 hover:!text-red-600 hover:shadow-md hover:shadow-red-100";

  return (
    <nav className="sticky top-0 z-50 w-full border-b border-slate-200 bg-white/95 backdrop-blur-xl">
      <div className="max-w-7xl mx-auto px-6 lg:px-8">
        <div className="relative h-[76px] flex items-center justify-between">

          {/* Logo - Left */}
          <Link
            to="/"
            onClick={closeMenu}
            className="flex items-center gap-3 group shrink-0"
          >
            <div className="relative">
              <div className="absolute inset-0 rounded-2xl bg-blue-500 blur-lg opacity-20 group-hover:opacity-35 transition-opacity" />

              <div className="relative flex h-12 w-12 items-center justify-center rounded-2xl bg-gradient-to-br from-blue-500 to-indigo-600 text-white shadow-lg shadow-blue-200/70 transition-transform duration-300 group-hover:scale-105">
                <Link2 size={25} strokeWidth={2.5} />
              </div>
            </div>

            <div>
              <div className="text-[25px] font-extrabold tracking-tight text-slate-900 leading-none">
                Tiny<span className="text-blue-600">Link</span>
              </div>

              <div className="mt-1.5 flex items-center gap-1.5">
                <span className="h-1.5 w-1.5 rounded-full bg-blue-500" />
                <span className="text-[9px] font-bold tracking-[2.5px] uppercase text-slate-400">
                  Smart URL Platform
                </span>
              </div>
            </div>
          </Link>

          {/* Navigation - Exact Center */}
          <div className="hidden md:flex items-center gap-2 absolute left-1/2 -translate-x-1/2">
            <NavLink to="/" end className={navClass}>
              <Home size={18} />
              Home
            </NavLink>

            {isAuthenticated && (
              <NavLink to="/dashboard" className={navClass}>
                <LayoutDashboard size={18} />
                Dashboard
              </NavLink>
            )}
          </div>

          {/* Right Side Actions */}
          <div className="hidden md:flex items-center shrink-0">
            {isAuthenticated ? (
              <button
                onClick={handleLogout}
                className={logoutButtonClass}
              >
                <LogOut
                  size={17}
                  className="transition-colors duration-300 group-hover:!text-red-600"
                />
                Logout
              </button>
            ) : (
              <div className="flex items-center gap-3">
                <Link
                  to="/login"
                  className="rounded-xl px-4 py-2.5 text-sm font-semibold text-slate-600 transition-colors hover:bg-slate-50 hover:text-blue-600"
                >
                  Login
                </Link>

                <Link
                  to="/register"
                  className="group flex items-center gap-2 rounded-xl bg-gradient-to-r from-blue-600 to-indigo-600 px-5 py-3 text-sm font-bold text-white shadow-md shadow-blue-200 transition-all duration-300 hover:-translate-y-0.5 hover:shadow-lg hover:shadow-blue-300"
                >
                  <Zap size={16} fill="currentColor" />
                  Get Started
                  <ArrowUpRight size={16} />
                </Link>
              </div>
            )}
          </div>

          {/* Mobile Menu Button */}
          <button
            onClick={() => setMobileMenuOpen(!mobileMenuOpen)}
            className="md:hidden flex h-10 w-10 items-center justify-center rounded-xl border border-slate-200 bg-white text-slate-700 hover:bg-slate-50"
            aria-label="Toggle navigation"
          >
            {mobileMenuOpen ? <X size={21} /> : <Menu size={21} />}
          </button>
        </div>

        {/* Mobile Navigation */}
        {mobileMenuOpen && (
          <div className="md:hidden border-t border-slate-100 py-4 space-y-2">
            <NavLink
              to="/"
              end
              onClick={closeMenu}
              className={navClass}
            >
              <Home size={18} />
              Home
            </NavLink>

            {isAuthenticated ? (
              <>
                <NavLink
                  to="/dashboard"
                  onClick={closeMenu}
                  className={navClass}
                >
                  <LayoutDashboard size={18} />
                  Dashboard
                </NavLink>

                <button
                  onClick={handleLogout}
                  className={logoutButtonClass}
                >
                  <LogOut
                    size={17}
                    className="transition-colors duration-300 group-hover:!text-red-600"
                  />
                  Logout
                </button>
              </>
            ) : (
              <>
                <Link
                  to="/login"
                  onClick={closeMenu}
                  className="flex items-center gap-2 rounded-xl px-4 py-3 text-sm font-semibold text-slate-600 hover:bg-slate-50"
                >
                  Login
                </Link>

                <Link
                  to="/register"
                  onClick={closeMenu}
                  className="flex items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-blue-600 to-indigo-600 px-4 py-3 text-sm font-bold text-white"
                >
                  <Zap size={16} />
                  Get Started
                  <ArrowUpRight size={16} />
                </Link>
              </>
            )}
          </div>
        )}
      </div>
    </nav>
  );
}

export default Navbar;
