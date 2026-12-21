import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode
} from "react";
import { apiCall, decodeClaims, getTokens, setTokens, subscribeUnauthorized } from "../api/client";

export type Role = "USER" | "ADMIN";

export interface AuthUser {
  userId: number;
  email: string;
  role: Role;
}

interface AuthContextValue {
  user: AuthUser | null;
  isAuthenticated: boolean;
  isAdmin: boolean;
  login: (email: string, password: string) => Promise<void>;
  register: (email: string, password: string) => Promise<void>;
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

interface AuthResultPayload {
  userId: number;
  email: string;
  role: string;
  accessToken: string;
  refreshToken: string;
}

/** Role vem dos claims do access token (guard lê do próprio JWT). */
function userFromTokens(accessToken: string): AuthUser | null {
  const claims = decodeClaims(accessToken);
  if (!claims || typeof claims.sub !== "string") {
    return null;
  }
  const role = claims.role === "ADMIN" ? "ADMIN" : "USER";
  const email = typeof claims.email === "string" ? claims.email : "";
  const userId = Number(claims.sub);
  if (Number.isNaN(userId)) {
    // sub não numérico → sessão inválida (evita NaN silencioso; task 07).
    return null;
  }
  return { userId, email, role };
}

export function AuthProvider({ children }: { children: ReactNode }) {
  // Inicialização lazy: restaura a sessão do localStorage ANTES da primeira
  // render — guards (RequireAuth/RequireAdmin) avaliam a sessão correta mesmo
  // em reload de rota protegida (sem flicker para /login).
  const [user, setUser] = useState<AuthUser | null>(() => {
    const stored = getTokens();
    return stored ? userFromTokens(stored.accessToken) : null;
  });

  // Fase 11 / task 07: quando o refresh falha (401 duplo), o client avisa via
  // subscribeUnauthorized e aqui derrubamos a sessão de verdade — os guards
  // (RequireAuth/RequireAdmin) re-renderizam para /login em vez de exibirem a
  // UI "autenticada" sem tokens.
  useEffect(() => subscribeUnauthorized(() => setUser(null)), []);

  const login = useCallback(async (email: string, password: string) => {
    const result = await apiCall<AuthResultPayload>("POST", "/auth/login", {
      email,
      password
    });
    setTokens({ accessToken: result.accessToken, refreshToken: result.refreshToken });
    setUser(userFromTokens(result.accessToken));
  }, []);

  const register = useCallback(async (email: string, password: string) => {
    const result = await apiCall<AuthResultPayload>("POST", "/auth/register", {
      email,
      password
    });
    setTokens({ accessToken: result.accessToken, refreshToken: result.refreshToken });
    setUser(userFromTokens(result.accessToken));
  }, []);

  const logout = useCallback(() => {
    setTokens(null);
    setUser(null);
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      isAuthenticated: user !== null,
      isAdmin: user?.role === "ADMIN",
      login,
      register,
      logout
    }),
    [user, login, register, logout]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error("useAuth fora do AuthProvider");
  }
  return context;
}