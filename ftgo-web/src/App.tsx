import { useEffect, useState } from 'react';
import type { Me } from './api';
import { api, ApiError, csrfToken } from './api';
import { Customer } from './Customer';
import { Deliveries } from './Deliveries';
import { explain } from './hooks';
import { Kitchen } from './Kitchen';
import { Problem } from './parts';

// The pages only hide what a user cannot do. The services decide.
const PAGES = [
  { name: 'Kitchen', role: 'restaurant', Page: Kitchen },
  { name: 'Deliveries', role: 'courier', Page: Deliveries },
  { name: 'Order food', role: undefined, Page: Customer },
];

export function App() {
  const [me, setMe] = useState<Me | 'nobody'>();
  const [error, setError] = useState<string>();
  const [chosen, setChosen] = useState<string>();

  useEffect(() => {
    api.me().then(setMe, e => e instanceof ApiError && e.status === 401 ? setMe('nobody') : setError(explain(e)));
  }, []);

  if (error) return <main><Problem text={error} /></main>;
  if (!me) return null;
  if (me === 'nobody') return <Login />;

  const pages = PAGES.filter(p => !p.role || me.roles.includes(p.role));
  const current = pages.find(p => p.name === chosen) ?? pages[0]!;
  return (
    <>
      <header>
        <h1>FTGO</h1>
        {pages.length > 1 && <nav>
          {pages.map(p => (
            <button key={p.name} aria-current={p === current ? 'page' : undefined} onClick={() => setChosen(p.name)}>
              {p.name}
            </button>
          ))}
        </nav>}
        {/* a form and not fetch(): the browser has to follow the redirect to Keycloak and back */}
        <form method="post" action="/logout">
          <input type="hidden" name="_csrf" value={csrfToken()} />
          <span>{me.name}</span>
          <button className="quiet">Log out</button>
        </form>
      </header>
      <main><current.Page /></main>
    </>
  );
}

function Login() {
  const failed = new URLSearchParams(location.search).get('login') === 'failed';
  return (
    <main className="login">
      <h1>FTGO</h1>
      <p>Order from a kitchen near you, and watch the order on its way.</p>
      <a className="button" href="/oauth2/authorization/ftgo">Log in</a>
      <Problem text={failed ? 'The login did not work. Try again.' : undefined} />
    </main>
  );
}
