import { useEffect, useState } from "react";
import { useParams } from "react-router-dom";
import { apiCall } from "../../api/client";
import type { Product } from "../../api/types";

/** Detalhe do produto (task 03): GET /products/{id}. */
export function ProductPage() {
  const { id } = useParams();
  const [product, setProduct] = useState<Product | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    apiCall<Product>("GET", `/products/${id}`)
      .then(setProduct)
      .catch((err) => setError(err instanceof Error ? err.message : String(err)));
  }, [id]);

  if (error) {
    return (
      <main className="page">
        <h1>Produto</h1>
        <p className="error">{error}</p>
      </main>
    );
  }

  return (
    <main className="page">
      <h1>Produto</h1>
      {product === null ? (
        <p>Carregando...</p>
      ) : (
        <div className="detail">
          <h2>{product.name}</h2>
          <p>{product.description ?? "Sem descrição."}</p>
          <p>Categoria: {product.category}</p>
          <p>Preço: {product.price.toFixed(2)}</p>
          <p>Estoque: {product.stock}</p>
        </div>
      )}
    </main>
  );
}