import { cleanup, configure, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, expect, test, vi } from 'vitest';
import { App } from './App';
import { ApiError, untilKnown } from './api';

configure({ asyncUtilTimeout: 15_000 });

type Answer = number | object | ((body: any) => number | object);
let answers: Record<string, Answer>;
let requests: { path: string; csrf: string | null; body: any }[];

beforeEach(() => {
  requests = [];
  document.cookie = 'XSRF-TOKEN=secret';
  vi.stubGlobal('fetch', async (path: string, init: RequestInit = {}) => {
    const body = init.body ? JSON.parse(String(init.body)) : undefined;
    const key = `${init.method ?? 'GET'} ${path}`;
    if (init.method) requests.push({ path, csrf: new Headers(init.headers).get('X-XSRF-TOKEN'), body });
    let answer = answers[key] ?? 404;
    if (typeof answer === 'function') answer = answer(body);
    return typeof answer === 'number' ? new Response('', { status: answer }) : Response.json(answer);
  });
});

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

test('nobody is logged in: offers the login', async () => {
  answers = { 'GET /me': 401 };
  render(<App />);
  const link = await screen.findByRole('link', { name: 'Log in' });
  expect(link.getAttribute('href')).toBe('/oauth2/authorization/ftgo');
});

test('a customer orders food and sees the order at once', async () => {
  let orders: object[] = [];
  answers = {
    'GET /me': { name: 'alice', roles: [] },
    'GET /consumers': [{ consumerId: 7 }],
    'GET /restaurants': [{ id: 3, name: 'Ajanta', menu: { menuItems: [{ id: '1', name: 'Soup', price: '4.10' }] } }],
    'GET /orders?consumerId=7': () => ({ orders }),
    'POST /orders': { orderId: 99 },
  };
  render(<App />);
  const user = userEvent.setup();

  await user.click(await screen.findByRole('button', { name: /Ajanta/ }));
  await user.click(screen.getByRole('button', { name: 'More Soup' }));
  await user.click(screen.getByRole('button', { name: 'More Soup' }));
  for (const [label, text] of [['Street', '9 Amazing View'], ['City', 'Oakland'], ['State', 'CA'], ['ZIP', '94612']] as const) {
    await user.type(screen.getByLabelText(label), text);
  }
  await user.click(screen.getByRole('button', { name: 'Place order, 8.20' }));

  // the order history does not know it yet
  await screen.findByText(/#99/);
  screen.getByText('Checking');
  expect(requests).toHaveLength(1);
  expect(requests[0]).toMatchObject({
    path: '/orders', csrf: 'secret',
    body: { consumerId: 7, restaurantId: 3, lineItems: [{ menuItemId: '1', quantity: 2 }] },
  });

  orders = [{ orderId: '99', status: 'APPROVED', restaurantName: 'Ajanta' }];
  await screen.findByText('Approved');
  expect(screen.getAllByText(/#99/)).toHaveLength(1);
});

test('a restaurant accepts a ticket', async () => {
  let state = 'AWAITING_ACCEPTANCE';
  answers = {
    'GET /me': { name: 'rita', roles: ['restaurant'] },
    'GET /restaurants?mine=true': [{ id: 3, name: 'Ajanta', menu: { menuItems: [] } }],
    'GET /tickets': () => [{ id: 99, restaurantId: 3, state, readyBy: state === 'ACCEPTED' ? '2026-12-30T10:00:00' : null,
      lineItems: [{ menuItemId: '1', name: 'Soup', quantity: 2 }] }],
    'POST /tickets/99/accept': () => {
      state = 'ACCEPTED';
      return 200;
    },
  };
  render(<App />);
  await userEvent.click(await screen.findByRole('button', { name: 'Accept' }));

  await screen.findByText('Accepted');
  // UTC and without a zone, like the services want it
  expect(requests[0]!.body.readyBy).toMatch(/^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d$/);
  expect(new Date(requests[0]!.body.readyBy + 'Z').getTime()).toBeGreaterThan(Date.now());
});

test('a restaurant accepts a ticket that is already accepted', async () => {
  answers = {
    'GET /me': { name: 'rita', roles: ['restaurant'] },
    'GET /restaurants?mine=true': [{ id: 3, name: 'Ajanta', menu: { menuItems: [] } }],
    'GET /tickets': [{ id: 99, restaurantId: 3, state: 'AWAITING_ACCEPTANCE', readyBy: null, lineItems: [] }],
    'POST /tickets/99/accept': 409,
  };
  render(<App />);
  await userEvent.click(await screen.findByRole('button', { name: 'Accept' }));

  await screen.findByText('Too late, this has already changed.');
});

test('a courier starts to take deliveries', async () => {
  let available = false;
  const address = (street1: string) => ({ street1, city: 'Oakland', state: 'CA', zip: '94612' });
  answers = {
    'GET /me': { name: 'carl', roles: ['courier'] },
    'GET /couriers/me': () => ({ available, deliveries: available ? [{ id: 99, state: 'SCHEDULED', readyBy: null,
      pickupAddress: address('1 Main St'), deliveryAddress: address('9 Amazing View') }] : [] }),
    'POST /couriers/me/availability': (body: { available: boolean }) => {
      available = body.available;
      return 200;
    },
  };
  render(<App />);
  await userEvent.click(await screen.findByRole('button', { name: 'Start taking deliveries' }));
  await screen.findByText('9 Amazing View, Oakland');
  screen.getByRole('button', { name: 'Stop taking deliveries' });
});

test('waits while the services do not know the consumer, but only for 403', async () => {
  let calls = 0;
  await expect(untilKnown(async () => {
    if (++calls < 3) throw new ApiError(403);
    return 'known';
  }, 5, 1)).resolves.toBe('known');

  await expect(untilKnown(async () => {
    throw new ApiError(500);
  }, 5, 1)).rejects.toThrow('500');
  await waitFor(() => expect(calls).toBe(3));
});
