import { useEffect, useState } from "react";
import { apiCall } from "../../api/client";
import type { PaymentRecord } from "../../api/types";

/** Admin — pagamentos (task 04): GET /admin/payments (RPC ListPayments). */
export function AdminPaymentsPage() {
  const [payments, setPayments] = useState<PaymentRecord[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    apiCall<PaymentRecord[]>("GET", "/admin/payments")
      .then(setPayments)
      .catch((err) => setError(err instanceof Error ? err.message : String(err)));
  }, []);

  if (error) {
    return (
      <main className="page">
        <h1>Admin — Pagamentos</h1>
        <p className="error">{error}</p>
      </main>
    );
  }

  return (
    <main className="page">
      <h1>Admin — Pagamentos</h1>
      {payments === null ? (
        <p>Carregando...</p>
      ) : payments.length === 0 ? (
        <p>Nenhum pagamento.</p>
      ) : (
        <table>
          <thead>
            <tr>
              <th>id</th>
              <th>Pedido</th>
              <th>Valor</th>
              <th>Status</th>
              <th>Idempotency key</th>
            </tr>
          </thead>
          <tbody>
            {payments.map((payment) => (
              <tr key={payment.id}>
                <td>{payment.id}</td>
                <td>#{payment.orderId}</td>
                <td>{payment.amount.toFixed(2)}</td>
                <td>{payment.status}</td>
                <td className="payload">{payment.idempotencyKey}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </main>
  );
}