import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Api, Occasion, SaisieOccasion, TYPES, TypeOccasion, messageErreur } from './api';

@Component({
  selector: 'app-occasions',
  imports: [FormsModule, RouterLink],
  template: `
    <h2>Occasions</h2>
    <ul class="liste">
      @for (o of occasions(); track o.id) {
        <li>
          <a [routerLink]="['/occasions', o.id]">{{ o.libelle }}</a>
          <small
            >{{ TYPES[o.type] }} · {{ jourMois(o.dateReference) }}
            {{ o.recurrence === 'UNIQUE' ? '(' + o.dateReference.slice(0, 4) + ' seulement)' : '' }} ·
            {{ actives(o) }} personne(s)</small
          >
        </li>
      } @empty {
        <li class="vide">Aucune occasion pour l'instant.</li>
      }
    </ul>

    <form class="carte-form" (ngSubmit)="creer()">
      <h3>Nouvelle occasion</h3>
      <label>Libellé <input name="libelle" [(ngModel)]="saisie.libelle" placeholder="ex. Anniversaire de Papa" /></label>
      <label
        >Type
        <select name="type" [(ngModel)]="saisie.type">
          @for (t of types; track t) {
            <option [value]="t">{{ TYPES[t] }}</option>
          }
        </select>
      </label>
      <label>Date <input name="date" type="date" [(ngModel)]="saisie.dateReference" /></label>
      <label
        >Récurrence
        <select name="recurrence" [(ngModel)]="saisie.recurrence">
          <option value="ANNUELLE">Chaque année</option>
          <option value="UNIQUE">Une seule fois</option>
        </select>
      </label>
      <button type="submit" [disabled]="!saisie.libelle.trim() || !saisie.dateReference">Ajouter</button>
      @if (erreur()) {
        <p role="alert">{{ erreur() }}</p>
      }
    </form>
  `,
})
export class Occasions {
  private readonly api = inject(Api);
  protected readonly occasions = signal<Occasion[]>([]);
  protected readonly erreur = signal('');
  protected readonly TYPES = TYPES;
  protected readonly types = Object.keys(TYPES) as TypeOccasion[];
  protected saisie: SaisieOccasion = Occasions.vide();

  constructor() {
    this.charger();
  }

  protected jourMois(iso: string): string {
    return new Date(iso + 'T12:00:00').toLocaleDateString('fr-FR', { day: 'numeric', month: 'long' });
  }

  protected actives(o: Occasion): number {
    return o.personnes.filter((l) => l.actif).length;
  }

  protected creer(): void {
    this.erreur.set('');
    this.api.creerOccasion(this.saisie).subscribe({
      next: () => {
        this.saisie = Occasions.vide();
        this.charger();
      },
      error: (e) => this.erreur.set(messageErreur(e)),
    });
  }

  private charger(): void {
    this.api.occasions().subscribe((o) => this.occasions.set(o));
  }

  private static vide(): SaisieOccasion {
    return { libelle: '', type: 'ANNIVERSAIRE', dateReference: '', recurrence: 'ANNUELLE' };
  }
}
