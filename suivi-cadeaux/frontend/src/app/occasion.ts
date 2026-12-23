import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Api, Occasion, Personne, SaisieOccasion, TYPES, TypeOccasion, euros, messageErreur, nombre } from './api';

@Component({
  selector: 'app-occasion',
  imports: [FormsModule, RouterLink],
  template: `
    <p><a routerLink="/occasions">← Occasions</a></p>
    @if (saisie(); as s) {
      <form class="carte-form" (ngSubmit)="enregistrer()">
        <h2>{{ occasion()?.libelle }}</h2>
        <label>Libellé <input name="libelle" [(ngModel)]="s.libelle" /></label>
        <label
          >Type
          <select name="type" [(ngModel)]="s.type">
            @for (t of types; track t) {
              <option [value]="t">{{ TYPES[t] }}</option>
            }
          </select>
        </label>
        <label>Date <input name="date" type="date" [(ngModel)]="s.dateReference" /></label>
        <label
          >Récurrence
          <select name="recurrence" [(ngModel)]="s.recurrence">
            <option value="ANNUELLE">Chaque année</option>
            <option value="UNIQUE">Une seule fois</option>
          </select>
        </label>
        <div class="actions">
          <button type="submit">Enregistrer</button>
          <button type="button" class="danger" (click)="supprimer()">Supprimer…</button>
        </div>
      </form>

      <h3>Personnes concernées</h3>
      <ul class="liste">
        @for (l of occasion()?.personnes ?? []; track l.personneId) {
          <li [class.inactif]="!l.actif">
            <a [routerLink]="['/personnes', l.personneId]">{{ l.nom }}</a>
            <small
              >{{ l.budget == null ? 'budget habituel' : 'budget ' + euros(l.budget)
              }}{{ l.actif ? '' : ' · retirée (historique gardé)' }}</small
            >
            @if (l.actif) {
              <button type="button" class="petit" (click)="retirer(l.personneId)">Retirer</button>
            } @else {
              <button type="button" class="petit" (click)="lier(l.personneId, l.budget)">Rajouter</button>
            }
          </li>
        } @empty {
          <li class="vide">Personne pour l'instant.</li>
        }
      </ul>

      @if (disponibles().length) {
        <form class="carte-form ligne" (ngSubmit)="lier(personneChoisie, nombre(budget))">
          <label
            >Ajouter
            <select name="personne" [(ngModel)]="personneChoisie">
              @for (p of disponibles(); track p.id) {
                <option [ngValue]="p.id">{{ p.nom }}</option>
              }
            </select>
          </label>
          <label
            >Budget (€, facultatif)
            <input name="budget" type="number" min="0" step="1" [(ngModel)]="budget"
          /></label>
          <button type="submit" [disabled]="personneChoisie == null">Ajouter</button>
        </form>
      }
      @if (message()) {
        <p role="status">{{ message() }}</p>
      }
    }
  `,
})
export class OccasionDetail {
  private readonly api = inject(Api);
  private readonly router = inject(Router);
  readonly id = input.required<string>();

  protected readonly occasion = signal<Occasion | null>(null);
  protected readonly saisie = signal<SaisieOccasion | null>(null);
  protected readonly personnes = signal<Personne[]>([]);
  protected readonly message = signal('');
  protected readonly disponibles = computed(() => {
    const liees = new Set(this.occasion()?.personnes.map((l) => l.personneId) ?? []);
    return this.personnes().filter((p) => !liees.has(p.id));
  });
  protected readonly TYPES = TYPES;
  protected readonly types = Object.keys(TYPES) as TypeOccasion[];
  protected readonly euros = euros;
  protected readonly nombre = nombre;
  protected personneChoisie: number | null = null;
  protected budget: number | string | null = null;

  constructor() {
    effect(() => this.charger(+this.id()));
  }

  protected enregistrer(): void {
    this.api.modifierOccasion(+this.id(), this.saisie()!).subscribe({
      next: (o) => {
        this.afficher(o);
        this.message.set('Enregistré.');
      },
      error: (e) => this.message.set(messageErreur(e)),
    });
  }

  protected supprimer(): void {
    const id = +this.id();
    this.api.cadeauxDOccasion(id).subscribe(({ cadeaux }) => {
      const texte = `Supprimer « ${this.occasion()?.libelle} » et ses ${cadeaux} cadeau(x), toutes années comprises ? C'est définitif.`;
      if (confirm(texte)) {
        this.api.supprimerOccasion(id).subscribe(() => this.router.navigate(['/occasions']));
      }
    });
  }

  protected lier(personneId: number | null, budget: number | null): void {
    if (personneId == null) return;
    this.api.lier(+this.id(), personneId, budget).subscribe({
      next: (o) => {
        this.afficher(o);
        this.budget = null;
      },
      error: (e) => this.message.set(messageErreur(e)),
    });
  }

  protected retirer(personneId: number): void {
    this.api.retirer(+this.id(), personneId).subscribe({
      next: (o) => this.afficher(o),
      error: (e) => this.message.set(messageErreur(e)),
    });
  }

  private charger(id: number): void {
    this.api.occasion(id).subscribe((o) => this.afficher(o));
    this.api.personnes().subscribe((p) => this.personnes.set(p));
  }

  private afficher(o: Occasion): void {
    this.occasion.set(o);
    this.saisie.set({ libelle: o.libelle, type: o.type, dateReference: o.dateReference, recurrence: o.recurrence });
    queueMicrotask(() => (this.personneChoisie = this.disponibles()[0]?.id ?? null));
  }
}
