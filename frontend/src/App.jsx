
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

function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <div className="min-h-screen flex flex-col">

          {/* Global Toast Notifications */}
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
              <Route path="/forgot-password" element={<ForgotPassword />} />
              <Route path="/reset-password" element={<ResetPassword />} />
              <Route path="/oauth2/callback" element={<OAuthCallback />} />
              <Route path="/register" element={<Register />} />

              <Route element={<ProtectedRoute />}>
                <Route path="/dashboard" element={<Dashboard />} />
                <Route
                  path="/analytics/:shortCode"
                  element={<Analytics />}
                />
              </Route>

              <Route
                path="*"
                element={
                  <div className="flex min-h-[60vh] items-center justify-center">
                    <h1 className="text-3xl font-bold">
                      404 - Page Not Found
                    </h1>
                  </div>
                }
              />
            </Routes>
          </main>

          <Footer />

        </div>
      </AuthProvider>
    </BrowserRouter>
  );
}

export default App;
