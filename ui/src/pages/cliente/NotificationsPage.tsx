import { useCallback, useEffect, useState } from "react";
import { apiCall } from "../../api/client";
import type { NotificationRecord } from "../../api/types";

/**
 * Notificações (task 03): GET /notifications?limit=50. Notificações são
 * GLOBAIS (sem filtro por usuário — limitação registrada no plano); o cliente
 * vê o mesmo histórico que o admin. Botão de atualizar (sem polling automático).
 */
export function NotificationsPage() {
  const [notifications, setNotifications] = useState<NotificationRecord[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(() => {
    apiCall<NotificationRecord[]>("GET", "/notifications?limit=50")
      .then(setNotifications)
      .catch((err) => setError(err instanceof Error ? err.message : String(err)));
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  if (error) {
    return (
      <main className="page">
        <h1>Notificações</h1>
        <p className="error">{error}</p>
      </main>
    );
  }

  return (
    <main className="page">
      <h1>Notificações</h1>
      <button type="button" onClick={load}>Atualizar</button>
      {notifications === null ? (
        <p>Carregando...</p>
      ) : notifications.length === 0 ? (
        <p>Nenhuma notificação.</p>
      ) : (
        <table>
          <thead>
            <tr>
              <th>Evento</th>
              <th>Payload</th>
              <th>Status</th>
              <th>Enviado em</th>
            </tr>
          </thead>
          <tbody>
            {notifications.map((notification) => (
              <tr key={notification.id}>
                <td>{notification.eventType}</td>
                <td className="payload">{notification.payload}</td>
                <td>{notification.status}</td>
                <td>{new Date(notification.sentAt).toLocaleString("pt-BR")}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </main>
  );
}