import { useEffect, useState } from "react";
import { apiCall } from "../../api/client";
import type { Order } from "../../api/types";

/** Admin — todos os pedidos (task 04): GET /admin/orders (RPC ListAllOrders). */
export function AdminOrdersPage() {
  const [orders, setOrders] = useState<Order[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    apiCall<Order[]>("GET", "/admin/orders")
      .then(setOrders)
      .catch((err) => setError(err instanceof Error ? err.message : String(err)));
  }, []);

  if (error) {
    return (
      <main className="page">
        <h1>Admin — Pedidos</h1>
        <p className="error">{error}</p>
      </main>
    );
  }

  return (
    <main className="page">
      <h1>Admin — Pedidos</h1>
      {orders === null ? (
        <p>Carregando...</p>
      ) : orders.length === 0 ? (
        <p>Nenhum pedido.</p>
      ) : (
        <table>
          <thead>
            <tr>
              <th>Pedido</th>
              <th>Usuário</th>
              <th>Status</th>
              <th>Criado em</th>
              <th>Total</th>
            </tr>
          </thead>
          <tbody>
            {orders.map((order) => (
              <tr key={order.id}>
                <td>#{order.id}</td>
                <td>{order.userId}</td>
                <td>
                  <span className={`badge badge-${order.status}`}>{order.status}</span>
                </td>
                <td>{new Date(order.createdAt).toLocaleString("pt-BR")}</td>
                <td>{order.total.toFixed(2)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </main>
  );
}