import { useState } from 'react';
import type { Ticket } from './api';
import { api } from './api';
import { useAction, usePolling } from './hooks';
import { AddressFields, clock, EmptyState, Problem, readAddress, Slip } from './parts';

export function Kitchen() {
  const restaurants = usePolling(api.myRestaurants, 10_000);
  const tickets = usePolling(api.tickets);
  const [adding, setAdding] = useState(false);
  if (!restaurants.data) return <Problem text={restaurants.error} />;
  if (restaurants.data.length === 0 || adding) {
    return <NewRestaurant
      onCancel={restaurants.data.length > 0 ? () => setAdding(false) : undefined}
      onDone={async () => {
        await restaurants.reload();
        setAdding(false);
      }} />;
  }
  const nameOf = (id: number) => restaurants.data?.find(r => r.id === id)?.name ?? '';

  return (
    <section>
      <div className="title">
        <div className="heading">
          <h2>Tickets</h2>
          {tickets.data && tickets.data.length > 0 && <span className="count">{tickets.data.length}</span>}
        </div>
        <button type="button" className="quiet" onClick={() => setAdding(true)}>Add a restaurant</button>
      </div>
      <div className="kitchen-layout">
        <div className="ticket-board">
          <Problem text={tickets.error} />
          {tickets.data?.length === 0 && (
            <EmptyState
              title="No tickets yet"
              text="When a customer orders, the ticket appears here and you can accept it."
            />
          )}
          <ul className="rail">
            {tickets.data?.map(t =>
              <TicketSlip key={t.id} ticket={t} restaurant={nameOf(t.restaurantId)} onChange={tickets.reload} />)}
          </ul>
        </div>
        <aside className="panel" aria-label="Your restaurants">
          <h3>Your restaurants</h3>
          <ul className="mine">
            {restaurants.data.map(r => (
              <li key={r.id} className="mine-item">
                <strong>{r.name}</strong>
                {r.menu.menuItems.length > 0 && (
                  <ul className="mine-menu">
                    {r.menu.menuItems.map(i => (
                      <li key={i.id}>
                        <span>{i.name}</span>
                        <span className="price">{i.price}</span>
                      </li>
                    ))}
                  </ul>
                )}
              </li>
            ))}
          </ul>
        </aside>
      </div>
    </section>
  );
}

const STATE: Record<string, [string, 'wait' | 'good' | 'off']> = {
  CREATE_PENDING: ['Checking', 'wait'],
  AWAITING_ACCEPTANCE: ['New', 'wait'],
  ACCEPTED: ['Accepted', 'good'],
  CANCEL_PENDING: ['Cancelling', 'off'],
  CANCELLED: ['Cancelled', 'off'],
};

function TicketSlip({ ticket, restaurant, onChange }: {
  ticket: Ticket; restaurant: string; onChange: () => Promise<void>;
}) {
  const { busy, error, run } = useAction();
  const [stamp, tone] = STATE[ticket.state] ?? [ticket.state, 'wait'];
  return (
    <Slip title={`#${ticket.id}  ${restaurant}`} stamp={stamp} tone={tone}>
      <ul className="lines">
        {ticket.lineItems.map(l => <li key={l.menuItemId}>{l.quantity} × {l.name}</li>)}
      </ul>
      {ticket.state === 'ACCEPTED' && ticket.readyBy && <p>Ready by {clock(ticket.readyBy)}</p>}
      {ticket.state === 'AWAITING_ACCEPTANCE' &&
        <form className="accept" action={form => run(async () => {
          await api.acceptTicket(ticket.id, Number(form.get('minutes')));
          await onChange();
        })}>
          <label>Ready in
            <select name="minutes" defaultValue="30">
              <option value="15">15 min</option>
              <option value="30">30 min</option>
              <option value="60">60 min</option>
            </select>
          </label>
          <button disabled={busy}>Accept</button>
        </form>}
      <Problem text={error} />
    </Slip>
  );
}

function NewRestaurant({ onDone, onCancel }: { onDone: () => Promise<void>; onCancel?: () => void }) {
  const { busy, error, run } = useAction();
  const [rows, setRows] = useState([1]);
  return (
    <section className="card narrow">
      <form onSubmit={event => {
        event.preventDefault();
        const form = new FormData(event.currentTarget);
        const menu = rows.map((row, index) => ({
          id: String(index + 1),
          name: String(form.get(`dish${row}`)).trim(),
          price: Number(form.get(`price${row}`)).toFixed(2),
        }));
        void run(async () => {
          await api.createRestaurant(String(form.get('name')).trim(), readAddress(form), menu);
          await onDone();
        });
      }}>
        <div className="title">
          <h2>Open a restaurant</h2>
          {onCancel && <button type="button" className="quiet" onClick={onCancel}>Back</button>}
        </div>
        <label>Restaurant name<input name="name" required /></label>
        <AddressFields legend="Pick up at" />
        <fieldset>
          <legend>Menu</legend>
          {rows.map(row => (
            <div className="row dish" key={row}>
              <label>Dish<input name={`dish${row}`} required /></label>
              <label>Price<input name={`price${row}`} type="number" min="0.01" step="0.01" required /></label>
            </div>
          ))}
          <button type="button" className="quiet" onClick={() => setRows(r => [...r, r.length + 1])}>Add a dish</button>
        </fieldset>
        <button disabled={busy}>Open restaurant</button>
        <Problem text={error} />
      </form>
    </section>
  );
}
