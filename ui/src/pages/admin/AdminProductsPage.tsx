import { FormEvent, useCallback, useEffect, useState } from "react";
import { apiCall } from "../../api/client";
import type { Product } from "../../api/types";

interface ProductForm {
  name: string;
  description: string;
  price: string;
  stock: string;
}

const EMPTY_FORM: ProductForm = { name: "", description: "", price: "", stock: "" };

/**
 * Admin — produtos (task 04): listagem + criar/editar/excluir.
 * CRUD reflete no catálogo do cliente (mesma rota GET /products).
 */
export function AdminProductsPage() {
  const [products, setProducts] = useState<Product[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [form, setForm] = useState<ProductForm>(EMPTY_FORM);
  const [busy, setBusy] = useState(false);

  const load = useCallback(() => {
    apiCall<Product[]>("GET", "/products")
      .then(setProducts)
      .catch((err) => setError(err instanceof Error ? err.message : String(err)));
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  function startEdit(product: Product) {
    setEditingId(product.id);
    setForm({
      name: product.name,
      description: product.description ?? "",
      price: String(product.price),
      stock: String(product.stock)
    });
    setError(null);
    setMessage(null);
  }

  function cancelEdit() {
    setEditingId(null);
    setForm(EMPTY_FORM);
  }

  async function submit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    setMessage(null);
    const body = {
      name: form.name,
      description: form.description,
      price: Number(form.price),
      stock: Number(form.stock)
    };
    try {
      if (editingId === null) {
        await apiCall<Product>("POST", "/products", body);
        setMessage(`Produto "${form.name}" criado.`);
      } else {
        await apiCall<Product>("PUT", `/products/${editingId}`, body);
        setMessage(`Produto #${editingId} atualizado.`);
      }
      cancelEdit();
      load();
    } catch (err) {
      setError(err instanceof Error ? err.message : String(err));
    } finally {
      setBusy(false);
    }
  }

  async function remove(product: Product) {
    setBusy(true);
    setError(null);
    try {
      await apiCall("DELETE", `/products/${product.id}`);
      setMessage(`Produto "${product.name}" excluído.`);
      if (editingId === product.id) {
        cancelEdit();
      }
      load();
    } catch (err) {
      setError(err instanceof Error ? err.message : String(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="page">
      <h1>Admin — Produtos</h1>
      {message && <p className="success">{message}</p>}
      {error && <p className="error">{error}</p>}

      <form onSubmit={submit} className="auth-form product-form">
        <h2>{editingId === null ? "Novo produto" : `Editar produto #${editingId}`}</h2>
        <label>
          Nome
          <input
            value={form.name}
            onChange={(event) => setForm({ ...form, name: event.target.value })}
            required
          />
        </label>
        <label>
          Descrição
          <input
            value={form.description}
            onChange={(event) => setForm({ ...form, description: event.target.value })}
          />
        </label>
        <label>
          Preço
          <input
            type="number"
            step="0.01"
            min="0"
            value={form.price}
            onChange={(event) => setForm({ ...form, price: event.target.value })}
            required
          />
        </label>
        <label>
          Estoque
          <input
            type="number"
            min="0"
            value={form.stock}
            onChange={(event) => setForm({ ...form, stock: event.target.value })}
            required
          />
        </label>
        <div className="form-actions">
          <button type="submit" disabled={busy}>
            {editingId === null ? "Criar" : "Salvar"}
          </button>
          {editingId !== null && (
            <button type="button" disabled={busy} onClick={cancelEdit}>
              Cancelar
            </button>
          )}
        </div>
      </form>

      {products === null ? (
        <p>Carregando...</p>
      ) : (
        <table>
          <thead>
            <tr>
              <th>Produto</th>
              <th>Categoria</th>
              <th>Preço</th>
              <th>Estoque</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {products.map((product) => (
              <tr key={product.id}>
                <td>
                  #{product.id} {product.name}
                </td>
                <td>{product.category}</td>
                <td>{product.price.toFixed(2)}</td>
                <td>{product.stock}</td>
                <td className="row-actions">
                  <button type="button" disabled={busy} onClick={() => startEdit(product)}>
                    Editar
                  </button>
                  <button type="button" disabled={busy} onClick={() => remove(product)}>
                    Excluir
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