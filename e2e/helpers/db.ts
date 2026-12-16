import { execFileSync } from 'node:child_process';
import { existsSync } from 'node:fs';
import { join, resolve } from 'node:path';

/**
 * Asserts via banco (Fase 8 / Task 01): psql through
 * `kubectl -n estudo exec deploy/postgres-<svc> -- psql` (1 Postgres por
 * serviço, ADR-004). Cobrem o que a borda REST não expõe:
 * - payment: idempotência (1 linha por pedido, idempotency_key única — D-013);
 * - catalog: estoque (reserva/liberação da saga);
 * - auth: users por e-mail do runId.
 *
 * Overrides de ambiente: KUBECTL_BIN (binário kubectl), E2E_K8S_NAMESPACE
 * (default `estudo`). Credenciais do banco: estudo/estudo (secret estudo-secrets).
 *
 * Resolução do kubectl: KUBECTL_BIN -> PATH -> `.tools/bin/kubectl` (as
 * ferramentas locais do repo ficam em .tools/, fora do PATH padrão da host).
 */

export type Service = 'auth' | 'catalog' | 'cart' | 'order' | 'payment' | 'notification';

const NAMESPACE = process.env.E2E_K8S_NAMESPACE ?? 'estudo';
const DB_USER = 'estudo';

function onPath(bin: string): boolean {
  return (process.env.PATH ?? '')
    .split(':')
    .some((dir) => dir.length > 0 && existsSync(join(dir, bin)));
}

/** Escolhe o binário kubectl: override explícito, PATH ou .tools/bin do repo. */
function resolveKubectl(): string {
  if (process.env.KUBECTL_BIN) {
    return process.env.KUBECTL_BIN;
  }
  if (onPath('kubectl')) {
    return 'kubectl';
  }
  for (const candidate of [
    resolve(process.cwd(), '../.tools/bin/kubectl'), // rodando em e2e/
    resolve(process.cwd(), '.tools/bin/kubectl'),    // rodando na raiz do repo
  ]) {
    if (existsSync(candidate)) {
      return candidate;
    }
  }
  return 'kubectl';
}

const KUBECTL = resolveKubectl();

/** Executa SQL no banco do serviço e devolve o stdout (tupe, sem cabeçalho). */
export function psql(service: Service, sql: string): string {
  try {
    return execFileSync(KUBECTL, [
      '-n', NAMESPACE,
      'exec', `deploy/postgres-${service}`, '--',
      'psql', '-U', DB_USER, '-d', `${service}_db`,
      '-t', '-A', '-F', '|', '-c', sql,
    ], { encoding: 'utf8', maxBuffer: 10 * 1024 * 1024 }).trim();
  } catch (error) {
    const stderr = (error as { stderr?: string }).stderr ?? '';
    throw new Error(`psql falhou em postgres-${service} (${service}_db): ${stderr || String(error)}`);
  }
}

/** Linhas como arrays de campos (separador '|'); saída vazia -> []. */
export function queryRows(service: Service, sql: string): string[][] {
  const output = psql(service, sql);
  if (!output) {
    return [];
  }
  return output.split('\n').filter(Boolean).map((line) => line.split('|'));
}

/** id do usuário pelo e-mail (auth_db.users); null se não existe. */
export function userIdByEmail(email: string): number | null {
  const rows = queryRows('auth', `SELECT id FROM users WHERE email = '${email}'`);
  return rows.length ? Number(rows[0][0]) : null;
}

/** ids dos pedidos do usuário (order_db.orders). */
export function orderIdsForUser(userId: number): number[] {
  return queryRows('order', `SELECT id FROM orders WHERE user_id = ${userId}`).map((row) => Number(row[0]));
}

/** Linha de payment (payment_db.payments). */
export interface PaymentRow {
  id: number;
  status: string;
  idempotencyKey: string;
}

/** Payments de um pedido (payment_db.payments por order_id). */
export function paymentsForOrder(orderId: number): PaymentRow[] {
  return queryRows('payment', `SELECT id, status, idempotency_key FROM payments WHERE order_id = ${orderId}`)
    .map((row) => ({ id: Number(row[0]), status: row[1], idempotencyKey: row[2] }));
}

/** Assert de idempotência (D-013): exatamente 1 payment por pedido e
 * idempotency_key = `order-<id>` (a key usada pela saga do order-service). */
export function assertSinglePayment(orderId: number): PaymentRow {
  const payments = paymentsForOrder(orderId);
  if (payments.length !== 1) {
    throw new Error(
      `idempotência: esperado exatamente 1 payment para o pedido ${orderId}, ` +
      `encontrados ${payments.length}`,
    );
  }
  const payment = payments[0];
  if (payment.idempotencyKey !== `order-${orderId}`) {
    throw new Error(
      `idempotência: key esperada "order-${orderId}", encontrada "${payment.idempotencyKey}"`,
    );
  }
  return payment;
}

/** Quantidade em estoque de um produto (catalog_db.stock); null se não há linha. */
export function stockForProduct(productId: number): number | null {
  const rows = queryRows('catalog', `SELECT quantity FROM stock WHERE product_id = ${productId}`);
  return rows.length ? Number(rows[0][0]) : null;
}