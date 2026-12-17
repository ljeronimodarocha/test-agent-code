import { useEffect, useState } from "react";
import { useParams } from "react-router-dom";
import { apiCall } from "../../api/client";
import type { Order } from "../../api/types";

/** Detalhe do pedido (task 03): GET /orders/{id} (items, total, createdAt, status). */
export function OrderDetailPage() {
  const { id } = useParams();
  const [order, setOrder] = useState<Order | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    apiCall<Order>("GET", `/orders/${id}`)
      .then(setOrder)
      .catch((err) => setError(err instanceof Error ? err.message : String(err)));
  }, [id]);

  if (error) {
    return (
      <main className="page">
        <h1>Pedido</h1>
        <p className="error">{error}</p>
      </main>
    );
  }

  return (
    <main className="page">
      <h1>Pedido</h1>
      {order === null ? (
        <p>Carregando...</p>
      ) : (
        <div className="detail">
          <p>
            Pedido <strong>#{order.id}</strong>{" "}
            <span className={`badge badge-${order.status}`}>{order.status}</span>
          </p>
          <p>Criado em: {new Date(order.createdAt).toLocaleString("pt-BR")}</p>
          <table>
            <thead>
              <tr>
                <th>Produto</th>
                <th>Qtd</th>
                <th>Preço unit.</th>
                <th>Subtotal</th>
              </tr>
            </thead>
            <tbody>
              {order.items.map((item) => (
                <tr key={item.productId}>
                  <td>{item.name}</td>
                  <td>{item.quantity}</td>
                  <td>{item.unitPrice.toFixed(2)}</td>
                  <td>{(item.quantity * item.unitPrice).toFixed(2)}</td>
                </tr>
              ))}
            </tbody>
          </table>
          <p className="cart-total">Total: {order.total.toFixed(2)}</p>
        </div>
      )}
    </main>
  );
}