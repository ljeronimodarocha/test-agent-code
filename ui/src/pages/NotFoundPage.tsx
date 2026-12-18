import { Link } from "react-router-dom";

/**
 * Página 404 (Fase 10 / task 05): rota catch-all (`path="*"`). Evita tela em
 * branco em caminho desconhecido, oferecendo a navegação de volta ao catálogo.
 * Renderizada fora dos guards (pública) para valer em qualquer estado de auth.
 */
export function NotFoundPage() {
  return (
    <main className="page">
      <h1>Página não encontrada</h1>
      <p className="error">O endereço acessado não existe neste app.</p>
      <p>
        <Link to="/">Voltar ao catálogo</Link>
      </p>
    </main>
  );
}
