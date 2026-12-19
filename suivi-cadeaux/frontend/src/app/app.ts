import { Component, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { toSignal } from '@angular/core/rxjs-interop';
import { catchError, of } from 'rxjs';

interface Info {
  application: string;
  version: string;
}

// Squelette (T1) : prouve que l'Angular servi en statique parle à l'API du même conteneur.
@Component({
  selector: 'app-root',
  template: `
    <h1>Suivi cadeaux</h1>
    @if (info(); as i) {
      <p>API joignable : {{ i.application }} {{ i.version }}</p>
    } @else {
      <p>API injoignable.</p>
    }
  `,
})
export class App {
  protected readonly info = toSignal(
    inject(HttpClient)
      .get<Info>('/api/info')
      .pipe(catchError(() => of(null))),
  );
}
