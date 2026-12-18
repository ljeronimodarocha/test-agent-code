import { Navigate, Outlet, Route, Routes, useLocation } from "react-router-dom";
import { useAuth } from "./auth/AuthContext";
import { Layout } from "./components/Layout";
import { LoginPage } from "./pages/cliente/LoginPage";
import { RegisterPage } from "./pages/cliente/RegisterPage";
import { CatalogPage } from "./pages/cliente/CatalogPage";
import { ProductPage } from "./pages/cliente/ProductPage";
import { CartPage } from "./pages/cliente/CartPage";
import { OrdersPage } from "./pages/cliente/OrdersPage";
import { OrderDetailPage } from "./pages/cliente/OrderDetailPage";
import { NotificationsPage } from "./pages/cliente/NotificationsPage";
import { AdminProductsPage } from "./pages/admin/AdminProductsPage";
import { AdminUsersPage } from "./pages/admin/AdminUsersPage";
import { AdminOrdersPage } from "./pages/admin/AdminOrdersPage";
import { AdminPaymentsPage } from "./pages/admin/AdminPaymentsPage";
import { NotFoundPage } from "./pages/NotFoundPage";

/** Guard de rota autenticada: sem token -> /login (volta depois). */
function RequireAuth() {
  const { isAuthenticated } = useAuth();
  const location = useLocation();
  if (!isAuthenticated) {
    return <Navigate to="/login" state={{ from: location.pathname }} replace />;
  }
  return <Outlet />;
}

/** Guard admin: exige role ADMIN dos claims (USER -> catálogo). */
function RequireAdmin() {
  const { isAuthenticated, isAdmin } = useAuth();
  const location = useLocation();
  if (!isAuthenticated) {
    return <Navigate to="/login" state={{ from: location.pathname }} replace />;
  }
  if (!isAdmin) {
    return <Navigate to="/" replace />;
  }
  return <Outlet />;
}

export default function App() {
  return (
    <Routes>
      {/* públicas */}
      <Route path="/login" element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />

      {/* área cliente (autenticada) */}
      <Route element={<RequireAuth />}>
        <Route element={<Layout />}>
          <Route path="/" element={<CatalogPage />} />
          <Route path="/products/:id" element={<ProductPage />} />
          <Route path="/cart" element={<CartPage />} />
          <Route path="/orders" element={<OrdersPage />} />
          <Route path="/orders/:id" element={<OrderDetailPage />} />
          <Route path="/notifications" element={<NotificationsPage />} />
        </Route>
      </Route>

      {/* área admin (role ADMIN) */}
      <Route element={<RequireAdmin />}>
        <Route element={<Layout />}>
          <Route path="/admin/products" element={<AdminProductsPage />} />
          <Route path="/admin/users" element={<AdminUsersPage />} />
          <Route path="/admin/orders" element={<AdminOrdersPage />} />
          <Route path="/admin/payments" element={<AdminPaymentsPage />} />
        </Route>
      </Route>

      {/* catch-all 404 (Fase 10 / task 05): caminho desconhecido -> página
          "não encontrada" (fora dos guards, vale em qualquer estado de auth). */}
      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  );
}