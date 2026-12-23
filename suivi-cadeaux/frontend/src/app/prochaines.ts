import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Api, Resume, TYPES, dateFr, euros, messageErreur } from './api';

@Component({
  selector: 'app-prochaines',
  imports: [RouterLink],
  template: `
    <div class="entete">
      <h2>Prochaines occasions</h2>
      <label
        >Horizon
        <select [value]="jours()" (change)="changer(+$any($event.target).value)">
          <option value="30">30 jours</option>
          <option value="60">60 jours</option>
          <option value="90">90 jours</option>
          <option value="366">un an</option>
        </select>
      </label>
    </div>
    @if (erreur()) {
      <p role="alert">{{ erreur() }}</p>
    }
    @for (c of cibles(); track c.id) {
      <a class="carte" [routerLink]="['/cibles', c.id]">
        <span class="jours" [class.urgent]="c.joursRestants <= 14">J-{{ c.joursRestants }}</span>
        <span class="corps">
          <strong>{{ c.personne }}</strong> · {{ c.occasion }}
          <small>{{ dateFr(c.date) }} · budget {{ euros(c.budget) }}</small>
        </span>
        @if (c.aPreparer) {
          <span class="badge a-preparer">à préparer</span>
        } @else if (c.offerts > 0) {
          <span class="badge fait">offert</span>
        } @else {
          <span class="badge engage">en cours</span>
        }
      </a>
    } @empty {
      @if (!chargement()) {
        <p class="vide">
          Rien dans cet horizon. Ajoute des <a routerLink="/personnes">personnes</a> et rattache-les à
          des <a routerLink="/occasions">occasions</a>.
        </p>
      }
    }
  `,
})
export class Prochaines {
  private readonly api = inject(Api);
  protected readonly cibles = signal<Resume[]>([]);
  protected readonly jours = signal(60);
  protected readonly chargement = signal(true);
  protected readonly erreur = signal('');
  protected readonly TYPES = TYPES;
  protected readonly dateFr = dateFr;
  protected readonly euros = euros;

  constructor() {
    this.charger();
  }

  protected changer(jours: number): void {
    this.jours.set(jours);
    this.charger();
  }

  private charger(): void {
    this.chargement.set(true);
    this.api.prochaines(this.jours()).subscribe({
      next: (c) => {
        this.cibles.set(c);
        this.chargement.set(false);
      },
      error: (e) => {
        this.erreur.set(messageErreur(e));
        this.chargement.set(false);
      },
    });
  }
}
