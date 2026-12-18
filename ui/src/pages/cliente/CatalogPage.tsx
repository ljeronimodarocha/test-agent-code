import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { apiCall } from "../../api/client";
import type { Product } from "../../api/types";

/** Catálogo (task 03): GET /products + adicionar ao carrinho com quantidade. */
export function CatalogPage() {
  const [products, setProducts] = useState<Product[] | null>(null);
  const [quantities, setQuantities] = useState<Record<number, number>>({});
  const [error, setError] = useState<string | null>(null);
  const [adding, setAdding] = useState<number | null>(null);
  const [message, setMessage] = useState<string | null>(null);

  useEffect(() => {
    apiCall<Product[]>("GET", "/products")
      .then(setProducts)
      .catch((err) => setError(err instanceof Error ? err.message : String(err)));
  }, []);

  async function addToCart(product: Product) {
    setAdding(product.id);
    setError(null);
    setMessage(null);
    try {
      await apiCall("POST", "/cart/items", {
        productId: product.id,
        quantity: quantities[product.id] ?? 1
      });
      setMessage(`"${product.name}" adicionado ao carrinho.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : String(err));
    } finally {
      setAdding(null);
    }
  }

  if (error) {
    return (
      <main className="page">
        <h1>Catálogo</h1>
        <p className="error">{error}</p>
      </main>
    );
  }

  return (
    <main className="page">
      <h1>Catálogo</h1>
      {message && <p className="success">{message}</p>}
      {products === null ? (
        <p>Carregando...</p>
      ) : products.length === 0 ? (
        <p>Catálogo vazio.</p>
      ) : (
        <table>
          <thead>
            <tr>
              <th>Produto</th>
              <th>Categoria</th>
              <th>Preço</th>
              <th>Estoque</th>
              <th>Qtd</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {products.map((product) => (
              <tr key={product.id}>
                <td>
                  <Link to={`/products/${product.id}`}>{product.name}</Link>
                </td>
                <td>{product.category}</td>
                <td>{product.price.toFixed(2)}</td>
                <td>{product.stock}</td>
                <td>
                  <input
                    type="number"
                    min={1}
                    value={quantities[product.id] ?? 1}
                    onChange={(event) =>
                      setQuantities({
                        ...quantities,
                        [product.id]: Math.max(1, Number(event.target.value))
                      })
                    }
                  />
                </td>
                <td>
                  <button
                    type="button"
                    disabled={adding === product.id || product.stock === 0}
                    onClick={() => addToCart(product)}
                  >
                    {adding === product.id ? "..." : "Adicionar"}
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </main>
  );
}