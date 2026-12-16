import { APIRequestContext, expect } from '@playwright/test';

/**
 * Poll assíncrono de notificações (Fase 8 / Task 01): a entrega via
 * RabbitMQ é eventual, então nunca se faz assert síncrono — polla
 * GET /notifications?limit=50 até aparecer o evento esperado com o
 * order_id (timeout ~10s, backoff de 500ms entre tentativas).
 *
 * Payload é o JSON do evento (order-service -> exchange orders.events):
 * { event, order_id, user_id, total, ... }; eventType = event.
 */

/** Visão de notificação devolvida pelo gateway (NotificationAdapter.toView). */
export interface NotificationView {
  id: number;
  eventType: string;
  payload: string;
  status: string;
  sentAt: string;
}

export interface WaitForEventOptions {
  /** Timeout total do poll (default ~10s). */
  timeoutMs?: number;
  /** Intervalo entre tentativas (default 500ms). */
  intervalMs?: number;
}

/** Aguarda (poll) a notificação `eventType` do pedido `orderId`. */
export async function waitForEvent(
  api: APIRequestContext,
  eventType: string,
  orderId: number,
  opts: WaitForEventOptions = {},
): Promise<NotificationView> {
  const timeoutMs = opts.timeoutMs ?? 10_000;
  const intervalMs = opts.intervalMs ?? 500;
  const deadline = Date.now() + timeoutMs;
  let last: NotificationView[] = [];

  while (Date.now() < deadline) {
    const response = await api.get('/notifications?limit=50');
    expect(response.status(), 'listar notificações deve retornar 200').toBe(200);
    const list = (await response.json()) as NotificationView[];
    last = list;

    const found = list.find((n) => matchesEvent(n, eventType, orderId));
    if (found) {
      return found;
    }
    await sleep(intervalMs);
  }

  throw new Error(
    `timeout de ${timeoutMs}ms aguardando evento "${eventType}" do pedido ${orderId}. ` +
    `Notificações vistas: ${JSON.stringify(last)}`,
  );
}

/** Casa eventType + order_id no payload JSON (com fallback textual). */
function matchesEvent(notification: NotificationView, eventType: string, orderId: number): boolean {
  if (notification.eventType !== eventType) {
    return false;
  }
  try {
    const payload = JSON.parse(notification.payload) as { order_id?: unknown };
    return String(payload.order_id) === String(orderId);
  } catch {
    return notification.payload.includes(`"order_id":${orderId}`);
  }
}

function sleep(ms: number): Promise<void> {
  return new Promise((resolve) => setTimeout(resolve, ms));
}