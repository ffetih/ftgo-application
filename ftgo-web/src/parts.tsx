import type { ReactNode } from 'react';
import type { Address } from './api';
import { fromServerTime } from './api';

export function Slip({ title, stamp, tone, children }: {
  title: string; stamp: string; tone: 'wait' | 'good' | 'off'; children?: ReactNode;
}) {
  return (
    <li className="slip-slot">
      <div className="slip">
        <div className="slip-head">
          <strong className="slip-title">{title}</strong>
          <span className={`stamp ${tone}`}>{stamp}</span>
        </div>
        {children}
      </div>
    </li>
  );
}

export function EmptyState({ title, text }: { title: string; text: string }) {
  return (
    <div className="empty">
      <p className="empty-title">{title}</p>
      <p className="empty-text">{text}</p>
    </div>
  );
}

export const Problem = ({ text }: { text?: string }) => text ? <p className="problem" role="alert">{text}</p> : null;

export const clock = (time: string) =>
  fromServerTime(time).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });

export const oneLine = (a: Address) => `${a.street1}, ${a.city}`;

export function AddressFields({ legend }: { legend: string }) {
  return (
    <fieldset>
      <legend>{legend}</legend>
      <label>Street<input name="street1" required autoComplete="address-line1" /></label>
      <div className="row">
        <label>City<input name="city" required autoComplete="address-level2" /></label>
        <label>State<input name="state" required autoComplete="address-level1" /></label>
        <label>ZIP<input name="zip" required autoComplete="postal-code" /></label>
      </div>
    </fieldset>
  );
}

export function readAddress(form: FormData): Address {
  const text = (name: string) => String(form.get(name)).trim();
  return { street1: text('street1'), city: text('city'), state: text('state'), zip: text('zip') };
}
