import { NavLink, Outlet } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";

/** Layout da área autenticada: header com navegação + logout (task 03). */
export function Layout() {
  const { user, isAdmin, logout } = useAuth();

  return (
    <>
      <header className="topbar">
        <nav className="topbar-nav">
          <NavLink to="/" end>Catálogo</NavLink>
          <NavLink to="/cart">Carrinho</NavLink>
          <NavLink to="/orders">Pedidos</NavLink>
          <NavLink to="/notifications">Notificações</NavLink>
          {isAdmin && (
            <>
              <NavLink to="/admin/products">Admin: Produtos</NavLink>
              <NavLink to="/admin/users">Admin: Usuários</NavLink>
              <NavLink to="/admin/orders">Admin: Pedidos</NavLink>
              <NavLink to="/admin/payments">Admin: Pagamentos</NavLink>
            </>
          )}
        </nav>
        <div className="topbar-user">
          <span>{user?.email}</span>
          <button type="button" className="link-button" onClick={logout}>
            Sair
          </button>
        </div>
      </header>
      <Outlet />
    </>
  );
}