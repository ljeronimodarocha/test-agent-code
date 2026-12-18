import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { apiCall } from "../../api/client";
import type { Order } from "../../api/types";

/** Meus pedidos (task 03): GET /orders com badge de status. */
export function OrdersPage() {
  const [orders, setOrders] = useState<Order[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    apiCall<Order[]>("GET", "/orders")
      .then(setOrders)
      .catch((err) => setError(err instanceof Error ? err.message : String(err)));
  }, []);

  if (error) {
    return (
      <main className="page">
        <h1>Meus pedidos</h1>
        <p className="error">{error}</p>
      </main>
    );
  }

  return (
    <main className="page">
      <h1>Meus pedidos</h1>
      {orders === null ? (
        <p>Carregando...</p>
      ) : orders.length === 0 ? (
        <p>Nenhum pedido ainda.</p>
      ) : (
        <table>
          <thead>
            <tr>
              <th>Pedido</th>
              <th>Status</th>
              <th>Criado em</th>
              <th>Total</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {orders.map((order) => (
              <tr key={order.id}>
                <td>#{order.id}</td>
                <td><span className={`badge badge-${order.status}`}>{order.status}</span></td>
                <td>{new Date(order.createdAt).toLocaleString("pt-BR")}</td>
                <td>{order.total.toFixed(2)}</td>
                <td><Link to={`/orders/${order.id}`}>Detalhar</Link></td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </main>
  );
}