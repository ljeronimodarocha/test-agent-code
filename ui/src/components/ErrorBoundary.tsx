import { Component, type ErrorInfo, type ReactNode } from "react";

interface Props {
  children: ReactNode;
}

interface State {
  hasError: boolean;
  message: string;
}

/**
 * Fallback de render (Fase 11 / task 07): erros de render fora de try/catch
 * nao derrubam a SPA sem aviso. Captura o erro, mostra um fallback com a
 * mensagem e um botao de reload. Estilos inline (self-contained — nao depende
 * do app.css).
 */
export class ErrorBoundary extends Component<Props, State> {
  state: State = { hasError: false, message: "" };

  static getDerivedStateFromError(error: Error): State {
    return { hasError: true, message: error.message };
  }

  componentDidCatch(error: Error, info: ErrorInfo): void {
    // eslint-disable-next-line no-console
    console.error("ErrorBoundary capturou erro de render:", error, info.componentStack);
  }

  render(): ReactNode {
    if (this.state.hasError) {
      return (
        <div
          style={{
            maxWidth: 480,
            margin: "4rem auto",
            padding: "2rem",
            textAlign: "center",
            fontFamily: "system-ui, sans-serif"
          }}
        >
          <h2 style={{ marginBottom: "0.5rem" }}>Algo deu errado</h2>
          <p style={{ color: "#555", marginBottom: "1rem" }}>
            {this.state.message || "Erro inesperado na interface."}
          </p>
          <button
            type="button"
            onClick={() => window.location.reload()}
            style={{
              padding: "0.5rem 1rem",
              cursor: "pointer",
              borderRadius: 6,
              border: "1px solid #999",
              background: "#f2f2f2"
            }}
          >
            Recarregar
          </button>
        </div>
      );
    }
    return this.props.children;
  }
}