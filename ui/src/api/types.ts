// Tipos dos payloads REST do gateway (espelham os adapters da Fase 4).

export interface Product {
  id: number;
  name: string;
  description: string | null;
  price: number;
  category: string;
  stock: number;
}

export interface CartItem {
  productId: number;
  name: string;
  quantity: number;
  unitPrice: number;
}

export interface Cart {
  cartId: number;
  userId: number;
  items: CartItem[];
  total: number;
}

export interface OrderItem {
  productId: number;
  name: string;
  quantity: number;
  unitPrice: number;
}

export interface Order {
  id: number;
  userId: number;
  status: "PENDING" | "CONFIRMED" | "CANCELLED" | string;
  createdAt: string;
  items: OrderItem[];
  total: number;
}

export interface NotificationRecord {
  id: number;
  eventType: string;
  payload: string;
  status: string;
  sentAt: string;
}

export interface UserRecord {
  id: number;
  email: string;
  role: string;
}

export interface PaymentRecord {
  id: number;
  orderId: number;
  amount: number;
  status: string;
  idempotencyKey: string;
}