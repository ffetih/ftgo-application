import { api } from './api';
import { useAction, usePolling } from './hooks';
import { clock, oneLine, Problem, Slip } from './parts';

export function Deliveries() {
  const { data: courier, error, reload } = usePolling(api.courier);
  const action = useAction();
  if (!courier) return <Problem text={error} />;

  return (
    <section>
      <div className="title">
        <h2>Deliveries</h2>
        <button aria-pressed={courier.available} className={courier.available ? 'quiet' : ''} disabled={action.busy}
                onClick={() => action.run(async () => {
                  await api.setAvailable(!courier.available);
                  await reload();
                })}>
          {courier.available ? 'Stop taking deliveries' : 'Start taking deliveries'}
        </button>
      </div>
      <Problem text={action.error ?? error} />
      {courier.deliveries.length === 0 &&
        <p>{courier.available ? 'Nothing to deliver yet. A new delivery appears here by itself.'
          : 'You get no deliveries until you start.'}</p>}
      <ul className="rail">
        {courier.deliveries.map(d => (
          <Slip key={d.id} title={`#${d.id}`} stamp={d.state === 'CANCELLED' ? 'Cancelled' : 'Yours'}
                tone={d.state === 'CANCELLED' ? 'off' : 'good'}>
            <dl>
              <dt>Pick up{d.readyBy && ` at ${clock(d.readyBy)}`}</dt>
              <dd>{oneLine(d.pickupAddress)}</dd>
              <dt>Bring to</dt>
              <dd>{oneLine(d.deliveryAddress)}</dd>
            </dl>
          </Slip>
        ))}
      </ul>
    </section>
  );
}
