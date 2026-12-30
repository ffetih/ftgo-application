import { api } from './api';
import { useAction, usePolling } from './hooks';
import { clock, EmptyState, oneLine, Problem, Slip } from './parts';

export function Deliveries() {
  const { data: courier, error, reload } = usePolling(api.courier);
  const action = useAction();
  if (!courier) return <Problem text={error} />;

  return (
    <section>
      <div className="title">
        <div className="heading">
          <h2>Deliveries</h2>
          {courier.deliveries.length > 0 && <span className="count">{courier.deliveries.length}</span>}
        </div>
      </div>
      <div className={`status-bar ${courier.available ? 'is-on' : 'is-off'}`}>
        <div className="status-copy">
          <span className="status-dot" aria-hidden="true" />
          <div>
            <strong>{courier.available ? 'Available for deliveries' : 'Not taking deliveries'}</strong>
            {!courier.available && <p>You get no deliveries until you start.</p>}
          </div>
        </div>
        <button
          type="button"
          className={courier.available ? 'quiet' : ''}
          disabled={action.busy}
          onClick={() => action.run(async () => {
            await api.setAvailable(!courier.available);
            await reload();
          })}
        >
          {courier.available ? 'Stop taking deliveries' : 'Start taking deliveries'}
        </button>
      </div>
      <Problem text={action.error ?? error} />
      {courier.available && courier.deliveries.length === 0 &&
        <EmptyState title="Nothing to deliver yet" text="A new delivery appears here by itself." />}
      <ul className="rail">
        {courier.deliveries.map(d => (
          <Slip key={d.id} title={`#${d.id}`} stamp={d.state === 'CANCELLED' ? 'Cancelled' : 'Yours'}
                tone={d.state === 'CANCELLED' ? 'off' : 'good'}>
            <dl className="route">
              <div className="stop">
                <dt>Pick up{d.readyBy && ` at ${clock(d.readyBy)}`}</dt>
                <dd>{oneLine(d.pickupAddress)}</dd>
              </div>
              <div className="stop">
                <dt>Bring to</dt>
                <dd>{oneLine(d.deliveryAddress)}</dd>
              </div>
            </dl>
          </Slip>
        ))}
      </ul>
    </section>
  );
}
