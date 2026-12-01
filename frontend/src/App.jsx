
import { BrowserRouter, Routes, Route } from "react-router-dom";
import { Toaster } from "react-hot-toast";

import { AuthProvider } from "./context/AuthContext";

import Navbar from "./components/Navbar";
import Footer from "./components/Footer";
import ProtectedRoute from "./components/ProtectedRoute";

import Home from "./pages/Home";
import Login from "./pages/Login";
import OAuthCallback from "./pages/OAuthCallback";
import Register from "./pages/Register";
import Dashboard from "./pages/Dashboard";
import Analytics from "./pages/Analytics";
import ForgotPassword from "./pages/ForgotPassword";
import ResetPassword from "./pages/ResetPassword";
import Error from "./pages/Error";

function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <div className="min-h-screen flex flex-col">

          <Toaster
            position="bottom-left"
            reverseOrder={false}
            toastOptions={{
              duration: 3000,
              style: {
                background: "#ffffff",
                color: "#1e293b",
                borderRadius: "12px",
                padding: "14px 16px",
                fontSize: "14px",
                boxShadow: "0 8px 25px rgba(0, 0, 0, 0.10)",
              },
              success: {
                iconTheme: {
                  primary: "#16a34a",
                  secondary: "#ffffff",
                },
              },
              error: {
                iconTheme: {
                  primary: "#dc2626",
                  secondary: "#ffffff",
                },
              },
            }}
          />

          <Navbar />

          <main className="flex-1">
            <Routes>
              <Route path="/" element={<Home />} />

              <Route path="/login" element={<Login />} />
              <Route path="/register" element={<Register />} />

              <Route
                path="/forgot-password"
                element={<ForgotPassword />}
              />

              <Route
                path="/reset-password"
                element={<ResetPassword />}
              />

              {/* OAuth2 callback */}
              <Route
                path="/oauth2/callback"
                element={<OAuthCallback />}
              />

              {/* Custom error page */}
              <Route path="/error" element={<Error />} />

              {/* Protected routes */}
              <Route element={<ProtectedRoute />}>
                <Route
                  path="/dashboard"
                  element={<Dashboard />}
                />

                <Route
                  path="/analytics/:shortCode"
                  element={<Analytics />}
                />
              </Route>

              {/* Unknown routes */}
              <Route path="*" element={<Error />} />

            </Routes>
          </main>

          <Footer />

        </div>
      </AuthProvider>
    </BrowserRouter>
  );
}

export default App;
