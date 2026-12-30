import { useState } from 'react';
import type { Order, OrderStatus, Restaurant } from './api';
import { api, untilKnown } from './api';
import { useAction, usePolling } from './hooks';
import { AddressFields, EmptyState, Problem, readAddress, Slip } from './parts';

const STATUS: Record<OrderStatus, { text: string; tone: 'wait' | 'good' | 'off' }> = {
  APPROVAL_PENDING: { text: 'Checking', tone: 'wait' },
  APPROVED: { text: 'Approved', tone: 'good' },
  REJECTED: { text: 'Rejected', tone: 'off' },
  CANCEL_PENDING: { text: 'Cancelling', tone: 'wait' },
  CANCELLED: { text: 'Cancelled', tone: 'off' },
  REVISION_PENDING: { text: 'Changing', tone: 'wait' },
};

const inCents = (price: string) => Math.round(Number(price) * 100);

export function Customer() {
  const { data: consumers, error, reload } = usePolling(api.myConsumers, 60_000);
  if (!consumers) return <Problem text={error} />;
  const consumer = consumers[0];
  return consumer ? <Shop consumerId={consumer.consumerId} /> : <Welcome onDone={reload} />;
}

function Welcome({ onDone }: { onDone: () => Promise<void> }) {
  const { busy, error, run } = useAction();
  return (
    <section className="card narrow">
      <form action={form => run(async () => {
        await api.createConsumer(String(form.get('firstName')), String(form.get('lastName')));
        await onDone();
      })}>
        <h2>Who is the food for?</h2>
        <div className="row">
          <label>First name<input name="firstName" required autoComplete="given-name" /></label>
          <label>Last name<input name="lastName" required autoComplete="family-name" /></label>
        </div>
        <button disabled={busy}>Save name</button>
        <Problem text={error} />
      </form>
    </section>
  );
}

function Shop({ consumerId }: { consumerId: number }) {
  const restaurants = usePolling(api.restaurants, 10_000);
  const orders = usePolling(() => untilKnown(() => api.orders(consumerId)));
  const [placed, setPlaced] = useState<Order[]>([]);
  const [chosen, setChosen] = useState<Restaurant>();
  // nothing to choose from when there is only one
  const open = chosen ?? (restaurants.data?.length === 1 ? restaurants.data[0] : undefined);

  // The order history gets a new order from an event, so for a moment only this page knows it.
  const known = orders.data ?? [];
  const all = [...placed.filter(p => !known.some(k => k.orderId === p.orderId)), ...known];

  return (
    <div className="columns">
      <section>
        <h2>{open ? 'Restaurants' : 'Choose a restaurant'}</h2>
        <Problem text={restaurants.error} />
        {restaurants.data?.length === 0 && (
          <EmptyState
            title="No restaurant is open yet"
            text="A restaurant owner has to add one before you can order."
          />
        )}
        <ul className="choices">
          {restaurants.data?.map(r => (
            <li key={r.id}>
              <button type="button" className="choice" aria-pressed={open?.id === r.id} onClick={() => setChosen(r)}>
                <strong>{r.name}</strong>
                <span>{r.menu.menuItems.map(i => i.name).join(', ')}</span>
                {open?.id !== r.id && <span className="open">See menu</span>}
              </button>
            </li>
          ))}
        </ul>
        {open && <Menu key={`${open.id}-${placed.length}`} restaurant={open} consumerId={consumerId} onPlaced={order => {
          setPlaced(before => [order, ...before]);
          setChosen(undefined);
        }} />}
      </section>
      <section>
        <div className="heading">
          <h2>Your orders</h2>
          {all.length > 0 && <span className="count">{all.length}</span>}
        </div>
        <Problem text={orders.error} />
        {all.length === 0 && (
          <EmptyState
            title="Nothing ordered yet"
            text="Choose something from a menu, add your address and place the order."
          />
        )}
        <ul className="rail">
          {all.map(o => <OrderSlip key={o.orderId} order={o} onChange={orders.reload} />)}
        </ul>
      </section>
    </div>
  );
}

function OrderSlip({ order, onChange }: { order: Order; onChange: () => Promise<void> }) {
  const { busy, error, run } = useAction();
  const status = STATUS[order.status];
  return (
    <Slip title={`#${order.orderId}  ${order.restaurantName}`} stamp={status.text} tone={status.tone}>
      {order.status === 'APPROVAL_PENDING' && <p className="slip-note">The kitchen and the card are being checked.</p>}
      {order.status === 'APPROVED' &&
        <button type="button" className="quiet" disabled={busy} onClick={() => run(async () => {
          await api.cancelOrder(order.orderId);
          await onChange();
        })}>Cancel order</button>}
      <Problem text={error} />
    </Slip>
  );
}

function Menu({ restaurant, consumerId, onPlaced }: {
  restaurant: Restaurant; consumerId: number; onPlaced: (order: Order) => void;
}) {
  const { busy, error, run } = useAction();
  const [quantities, setQuantities] = useState<Record<string, number>>({});
  const items = restaurant.menu.menuItems;
  const lineItems = items.map(i => ({ menuItemId: i.id, quantity: quantities[i.id] ?? 0 })).filter(l => l.quantity > 0);
  const total = items.reduce((sum, i) => sum + inCents(i.price) * (quantities[i.id] ?? 0), 0) / 100;

  const change = (id: string, by: number) =>
    setQuantities(q => ({ ...q, [id]: Math.max(0, (q[id] ?? 0) + by) }));

  return (
    <form className="card menu" onSubmit={event => {
      event.preventDefault(); // and not "action", which would empty the address when the order fails
      const address = readAddress(new FormData(event.currentTarget));
      void run(async () => {
        const { orderId } = await untilKnown(() => api.createOrder(consumerId, restaurant.id, address, lineItems));
        onPlaced({ orderId: String(orderId), status: 'APPROVAL_PENDING', restaurantName: restaurant.name });
      });
    }}>
      <div className="menu-head">
        <h3>{restaurant.name}</h3>
        <span className="menu-sub">Menu</span>
      </div>
      <ul className="items">
        {items.map(i => {
          const count = quantities[i.id] ?? 0;
          return (
            <li key={i.id} className={count > 0 ? 'picked' : undefined}>
              <span className="item-name">{i.name}</span>
              <span className="price">{i.price}</span>
              <span className="stepper">
                <button type="button" aria-label={`Less ${i.name}`} onClick={() => change(i.id, -1)}>−</button>
                <output aria-label={`Number of ${i.name}`}>{count}</output>
                <button type="button" aria-label={`More ${i.name}`} onClick={() => change(i.id, 1)}>+</button>
              </span>
            </li>
          );
        })}
      </ul>
      <div className="menu-section">
        <AddressFields legend="Deliver to" />
      </div>
      <button disabled={busy || lineItems.length === 0}>
        {lineItems.length === 0 ? 'Choose something to eat' : `Place order, ${total.toFixed(2)}`}
      </button>
      <Problem text={error} />
    </form>
  );
}
