// Everything the pages know about the backend. The browser has only a session cookie, the API gateway has the token.

export type Me = { name: string; roles: string[] };
export type Consumer = { consumerId: number };
export type MenuItem = { id: string; name: string; price: string };
export type Restaurant = { id: number; name: string; menu: { menuItems: MenuItem[] } };
export type Address = { street1: string; city: string; state: string; zip: string };
export type LineItem = { menuItemId: string; quantity: number };
export type OrderStatus =
  'APPROVAL_PENDING' | 'APPROVED' | 'REJECTED' | 'CANCEL_PENDING' | 'CANCELLED' | 'REVISION_PENDING';
export type Order = { orderId: string; status: OrderStatus; restaurantName: string };
export type Ticket = {
  id: number; restaurantId: number; state: string; readyBy: string | null;
  lineItems: { menuItemId: string; name: string; quantity: number }[];
};
export type Delivery = {
  id: number; state: string; readyBy: string | null; pickupAddress: Address; deliveryAddress: Address;
};
export type Courier = { available: boolean; deliveries: Delivery[] };

export class ApiError extends Error {
  constructor(readonly status: number) {
    super(`HTTP ${status}`);
  }
}

/** The gateway writes this cookie. A page of somebody else cannot read it, that is the whole protection. */
export function csrfToken(): string {
  return /(?:^|; )XSRF-TOKEN=([^;]*)/.exec(document.cookie)?.[1] ?? '';
}

async function call<T>(path: string, body?: unknown): Promise<T> {
  const response = await fetch(path, body === undefined ? {} : {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': csrfToken() },
    body: JSON.stringify(body),
  });
  if (!response.ok) {
    throw new ApiError(response.status);
  }
  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

/**
 * The other services hear about a new consumer from an event, a moment later. Until then they answer 403.
 */
export async function untilKnown<T>(request: () => Promise<T>, attempts = 15, pause = 1000): Promise<T> {
  for (; ;) {
    try {
      return await request();
    } catch (error) {
      if (!(error instanceof ApiError && error.status === 403) || --attempts <= 0) {
        throw error;
      }
      await new Promise(resolve => setTimeout(resolve, pause));
    }
  }
}

// The services use the local time of their container, that is UTC, and send it without a zone.
export const toServerTime = (date: Date) => date.toISOString().slice(0, 19);
export const fromServerTime = (time: string) => new Date(time + 'Z');

export const api = {
  me: () => call<Me>('/me'),

  myConsumers: () => call<Consumer[]>('/consumers'),
  createConsumer: (firstName: string, lastName: string) =>
    call<Consumer>('/consumers', { name: { firstName, lastName } }),

  restaurants: () => call<Restaurant[]>('/restaurants'),
  myRestaurants: () => call<Restaurant[]>('/restaurants?mine=true'),
  createRestaurant: (name: string, address: Address, menuItems: MenuItem[]) =>
    call<{ id: number }>('/restaurants', { name, address, menu: { menuItems } }),

  orders: async (consumerId: number) =>
    (await call<{ orders: Order[] }>(`/orders?consumerId=${consumerId}`)).orders,
  createOrder: (consumerId: number, restaurantId: number, deliveryAddress: Address, lineItems: LineItem[]) =>
    call<{ orderId: number }>('/orders', {
      consumerId, restaurantId, deliveryAddress, lineItems,
      deliveryTime: toServerTime(new Date(Date.now() + 60 * 60 * 1000)),
    }),
  cancelOrder: (orderId: string) => call<void>(`/orders/${orderId}/cancel`, {}),

  tickets: () => call<Ticket[]>('/tickets'),
  acceptTicket: (id: number, minutes: number) =>
    call<void>(`/tickets/${id}/accept`, { readyBy: toServerTime(new Date(Date.now() + minutes * 60 * 1000)) }),

  courier: () => call<Courier>('/couriers/me'),
  setAvailable: (available: boolean) => call<void>('/couriers/me/availability', { available }),
};
