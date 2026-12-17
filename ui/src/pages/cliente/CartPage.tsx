import { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { apiCall } from "../../api/client";
import type { Cart, Order } from "../../api/types";

/**
 * Carrinho (task 03): GET /cart + remover item + limpar + checkout.
 * Checkout CONFIRMED -> navega para o detalhe do pedido; falha (500 com erro
 * da saga) -> mostra o erro (carrinho preservado — OrderAdapter só limpa em
 * CONFIRMED).
 */
export function CartPage() {
  const navigate = useNavigate();
  const [cart, setCart] = useState<Cart | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(() => {
    setError(null);
    apiCall<Cart>("GET", "/cart")
      .then(setCart)
      .catch((err) => setError(err instanceof Error ? err.message : String(err)));
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  async function removeItem(productId: number) {
    setBusy(true);
    setError(null);
    try {
      setCart(await apiCall<Cart>("DELETE", `/cart/items/${productId}`));
    } catch (err) {
      setError(err instanceof Error ? err.message : String(err));
    } finally {
      setBusy(false);
    }
  }

  async function clear() {
    setBusy(true);
    setError(null);
    try {
      setCart(await apiCall<Cart>("DELETE", "/cart"));
    } catch (err) {
      setError(err instanceof Error ? err.message : String(err));
    } finally {
      setBusy(false);
    }
  }

  async function checkout() {
    setBusy(true);
    setError(null);
    try {
      const order = await apiCall<Order>("POST", "/orders/checkout");
      if (order.status === "CONFIRMED") {
        navigate(`/orders/${order.id}`, { replace: true });
        return;
      }
      setError(`Pedido ${order.id} ficou em ${order.status} (carrinho preservado).`);
    } catch (err) {
      // Falha da saga: HTTP 500 com a mensagem do OrderAdapter
      // ("saga falhou: pedido X ficou em Y (carrinho preservado)").
      setError(err instanceof Error ? err.message : String(err));
    } finally {
      setBusy(false);
      load();
    }
  }

  if (error) {
    return (
      <main className="page">
        <h1>Carrinho</h1>
        <p className="error">{error}</p>
        <button type="button" onClick={load}>Recarregar</button>
      </main>
    );
  }

  return (
    <main className="page">
      <h1>Carrinho</h1>
      {cart === null ? (
        <p>Carregando...</p>
      ) : cart.items.length === 0 ? (
        <p>Carrinho vazio.</p>
      ) : (
        <>
          <table>
            <thead>
              <tr>
                <th>Produto</th>
                <th>Qtd</th>
                <th>Preço unit.</th>
                <th>Subtotal</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {cart.items.map((item) => (
                <tr key={item.productId}>
                  <td>{item.name}</td>
                  <td>{item.quantity}</td>
                  <td>{item.unitPrice.toFixed(2)}</td>
                  <td>{(item.quantity * item.unitPrice).toFixed(2)}</td>
                  <td>
                    <button
                      type="button"
                      disabled={busy}
                      onClick={() => removeItem(item.productId)}
                    >
                      Remover
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          <p className="cart-total">Total: {cart.total.toFixed(2)}</p>
          <div className="cart-actions">
            <button type="button" disabled={busy} onClick={checkout}>
              {busy ? "Processando..." : "Checkout"}
            </button>
            <button type="button" disabled={busy} onClick={clear}>
              Limpar carrinho
            </button>
          </div>
        </>
      )}
    </main>
  );
}